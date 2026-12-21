package com.krachelfahd.transaction.client;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import feign.FeignException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(classes = KGuardClientIntegrationTest.FeignTestConfig.class)
class KGuardClientIntegrationTest {

    private static HttpServer server;
    private static int port;

    private static final AtomicReference<String> lastMethod = new AtomicReference<>();
    private static final AtomicReference<String> lastPath = new AtomicReference<>();
    private static final AtomicReference<String> lastBody = new AtomicReference<>();
    private static final AtomicInteger responseStatus = new AtomicInteger(200);
    private static final AtomicReference<String> responseBody = new AtomicReference<>("{}");

    @Configuration
    @ImportAutoConfiguration({
            FeignAutoConfiguration.class,
            HttpMessageConvertersAutoConfiguration.class,
            JacksonAutoConfiguration.class
    })
    @EnableFeignClients(clients = KGuardClient.class)
    static class FeignTestConfig {
    }

    @Autowired
    private KGuardClient client;

    @BeforeAll
    static void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        port = server.getAddress().getPort();
        server.createContext("/api/risks", KGuardClientIntegrationTest::handle);
        server.start();
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @BeforeEach
    void reset() {
        lastMethod.set(null);
        lastPath.set(null);
        lastBody.set(null);
        responseStatus.set(200);
        responseBody.set("{}");
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("clients.kguard.url", () -> "http://127.0.0.1:" + port);
    }

    private static void handle(HttpExchange exchange) throws IOException {
        lastMethod.set(exchange.getRequestMethod());
        lastPath.set(exchange.getRequestURI().getPath());
        lastBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));

        byte[] bytes = responseBody.get().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(responseStatus.get(), bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    @Test
    void assess_postsJsonRequestAndDeserializesKGuardAssessmentResponse() {
        responseStatus.set(200);
        responseBody.set("""
                {
                  "transactionId": "TXN-100",
                  "accountId": "ACC-1",
                  "beneficiary": "Salma",
                  "operationType": "NATIONAL_TRANSFER",
                  "amountMad": 1200.00,
                  "score": 40,
                  "level": "MODERATE",
                  "reviewStatus": "AWAITING_CONFIRMATION",
                  "signals": "Nouveau bénéficiaire +20; Montant élevé +20",
                  "createdAt": "2026-01-15T12:00:00Z",
                  "reviewedAt": null,
                  "reviewReason": null
                }
                """);

        KGuardClient.Assessment result = client.assess(new KGuardClient.Request(
                "TXN-100", "ACC-1", "Salma", "NATIONAL_TRANSFER",
                new BigDecimal("1200.00"), null, null
        ));

        assertThat(lastMethod.get()).isEqualTo("POST");
        assertThat(lastPath.get()).isEqualTo("/api/risks");
        assertThat(lastBody.get())
                .contains("\"transactionId\":\"TXN-100\"")
                .contains("\"accountId\":\"ACC-1\"")
                .contains("\"beneficiary\":\"Salma\"")
                .contains("\"operationType\":\"NATIONAL_TRANSFER\"")
                .contains("\"amountMad\":1200.00");

        assertThat(result.transactionId()).isEqualTo("TXN-100");
        assertThat(result.score()).isEqualTo(40);
        assertThat(result.level()).isEqualTo("MODERATE");
        assertThat(result.reviewStatus()).isEqualTo("AWAITING_CONFIRMATION");
        assertThat(result.signals()).isEqualTo("Nouveau bénéficiaire +20; Montant élevé +20");
    }

    @Test
    void get_fetchesRiskAssessmentByTransactionId() {
        responseStatus.set(200);
        responseBody.set("""
                {
                  "transactionId": "TXN-100",
                  "score": 10,
                  "level": "LOW",
                  "reviewStatus": "NORMAL",
                  "signals": ""
                }
                """);

        KGuardClient.Assessment result = client.get("TXN-100");

        assertThat(lastMethod.get()).isEqualTo("GET");
        assertThat(lastPath.get()).isEqualTo("/api/risks/TXN-100");
        assertThat(result.reviewStatus()).isEqualTo("NORMAL");
    }

    @Test
    void get_throwsNotFoundWhenKGuardReturns404() {
        responseStatus.set(404);
        responseBody.set("{\"status\":404,\"detail\":\"Évaluation introuvable\"}");

        assertThatThrownBy(() -> client.get("TXN-404"))
                .isInstanceOf(FeignException.NotFound.class);
    }

    @Test
    void assess_throwsConflictWhenKGuardReturns409() {
        responseStatus.set(409);
        responseBody.set("{\"status\":409,\"detail\":\"Identifiant déjà utilisé\"}");

        assertThatThrownBy(() -> client.assess(new KGuardClient.Request(
                "TXN-DUP", "ACC-1", "Salma", "NATIONAL_TRANSFER",
                new BigDecimal("100.00"), null, null
        ))).isInstanceOf(FeignException.Conflict.class);
    }

    @Test
    void get_throwsInternalServerErrorWhenKGuardReturns500() {
        responseStatus.set(500);
        responseBody.set("{\"status\":500}");

        assertThatThrownBy(() -> client.get("TXN-ERR"))
                .isInstanceOf(FeignException.InternalServerError.class);
    }
}
