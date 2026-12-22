package com.krachelfahd.rag.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class BankToolsTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private HttpServer server;
    private BankTools tools;

    private final List<String> recordedRequests = new CopyOnWriteArrayList<>();
    private final AtomicReference<String> lastBody = new AtomicReference<>();
    private final AtomicInteger status = new AtomicInteger(200);
    private final AtomicReference<String> responseJson = new AtomicReference<>("{}");

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/", this::handle);
        server.start();
        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        tools = new BankTools(
                RestClient.builder(),
                mapper,
                baseUrl,
                baseUrl,
                baseUrl,
                baseUrl,
                baseUrl,
                CircuitBreakerRegistry.ofDefaults()
        );
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        String query = exchange.getRequestURI().getRawQuery();
        String fullPath = exchange.getRequestURI().getPath() + (query == null ? "" : "?" + query);
        recordedRequests.add(exchange.getRequestMethod() + " " + fullPath);
        lastBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));

        byte[] bytes = responseJson.get().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status.get(), bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    @Test
    void account_sendsGetAndProjectsExpectedFields() throws Exception {
        responseJson.set("""
                {
                  "id": "ACC-1",
                  "iban": "MA99-SECRET",
                  "type": "ESSENTIEL",
                  "currency": "MAD",
                  "bookBalance": 5000.00,
                  "availableBalance": 4500.00,
                  "reservedAmount": 500.00,
                  "withdrawalLimit": 3000.00,
                  "cardLimit": 10000.00,
                  "transferLimit": 20000.00,
                  "status": "ACTIF"
                }
                """);

        JsonNode result = mapper.readTree(tools.account("ACC-1"));

        assertThat(recordedRequests).containsExactly("GET /api/accounts/ACC-1");
        assertThat(result.get("service").asText()).isEqualTo("account-service");
        assertThat(result.get("data").get("id").asText()).isEqualTo("ACC-1");
        assertThat(result.get("data").get("withdrawalLimit").decimalValue()).isEqualByComparingTo("3000.00");
        assertThat(result.get("data").has("iban")).isFalse();
    }

    @Test
    void feeAndConvert_sendExpectedPostParametersWithoutMutatingTransactions() throws Exception {
        responseJson.set("""
                { "ruleCode": "NATIONAL_1", "fee": 3.00, "total": 1003.00 }
                """);
        JsonNode feeResult = mapper.readTree(tools.fee("NATIONAL_TRANSFER", new BigDecimal("1000.00"), "MAD"));

        assertThat(recordedRequests).containsExactly("POST /api/fees/calculate");
        JsonNode feePayload = mapper.readTree(lastBody.get());
        assertThat(feePayload.get("type").asText()).isEqualTo("NATIONAL_TRANSFER");
        assertThat(feePayload.get("amount").decimalValue()).isEqualByComparingTo("1000.00");
        assertThat(feePayload.get("currency").asText()).isEqualTo("MAD");
        assertThat(feeResult.get("service").asText()).isEqualTo("fees-fx-service");

        responseJson.set("""
                { "convertedAmount": 1080.00 }
                """);
        JsonNode fxResult = mapper.readTree(tools.convert(new BigDecimal("100.00"), "EUR", "MAD"));

        assertThat(recordedRequests).containsExactly("POST /api/fees/calculate", "POST /api/fx/convert");
        JsonNode fxPayload = mapper.readTree(lastBody.get());
        assertThat(fxPayload.get("from").asText()).isEqualTo("EUR");
        assertThat(fxPayload.get("to").asText()).isEqualTo("MAD");
        assertThat(fxResult.get("data").get("convertedAmount").decimalValue()).isEqualByComparingTo("1080.00");
    }

    @Test
    void readOnlyTools_neverCreateCompleteCancelOrReverseTransactions() throws Exception {
        responseJson.set("""
                { "id": "TXN-1", "status": "PENDING" }
                """);
        tools.transaction("TXN-1");

        responseJson.set("""
                [{ "id": "TXN-1", "status": "PENDING" }]
                """);
        tools.accountTransactions("ACC-1");

        responseJson.set("""
                { "transactionId": "TXN-1", "score": 20, "level": "LOW", "reviewStatus": "NORMAL" }
                """);
        tools.risk("TXN-1");

        responseJson.set("""
                { "id": "N-1", "status": "SENT", "attempts": 1 }
                """);
        tools.notification("N-1");

        assertThat(recordedRequests).containsExactly(
                "GET /api/transactions/TXN-1",
                "GET /api/transactions?accountId=ACC-1",
                "GET /api/risks/TXN-1",
                "GET /api/notifications/N-1"
        );
        assertThat(recordedRequests).noneMatch(req ->
                req.contains("/complete") || req.contains("/cancel")
                        || req.contains("/fail") || req.contains("/reverse")
                        || req.equals("POST /api/transactions")
        );
    }

    @Test
    void returnsUnavailableEnvelopeWhenResourceAbsentOrServiceDown() throws Exception {
        status.set(404);
        responseJson.set("{\"status\":404}");
        JsonNode notFound = mapper.readTree(tools.transaction("TXN-404"));
        assertThat(notFound.get("available").asBoolean()).isFalse();
        assertThat(notFound.get("service").asText()).isEqualTo("transaction-service");

        status.set(503);
        responseJson.set("{\"status\":503}");
        JsonNode unavailable = mapper.readTree(tools.risk("TXN-1"));
        assertThat(unavailable.get("available").asBoolean()).isFalse();
        assertThat(unavailable.get("service").asText()).isEqualTo("kguard-service");
    }

    @Test
    void executeLlmTool_dispatchesValidArgsAndRejectsUnknownOrMissingParams() throws Exception {
        responseJson.set("{\"id\":\"ACC-1\",\"status\":\"ACTIF\"}");
        JsonNode ok = mapper.readTree(tools.executeLlmTool("get_account", "{\"id\":\"ACC-1\"}"));
        assertThat(ok.get("data").get("id").asText()).isEqualTo("ACC-1");

        JsonNode missing = mapper.readTree(tools.executeLlmTool("get_account", "{\"id\":\"\"}"));
        assertThat(missing.get("available").asBoolean()).isFalse();

        JsonNode unknown = mapper.readTree(tools.executeLlmTool("cancel_transaction", "{\"id\":\"TXN-1\"}"));
        assertThat(unknown.get("available").asBoolean()).isFalse();
        assertThat(unknown.get("service").asText()).isEqualTo("outil-inconnu");
    }

    @Test
    void llmToolDefinitions_exposesOnlySevenReadAndCalculationTools() {
        List<String> names = tools.llmToolDefinitions().stream()
                .map(def -> ((java.util.Map<?, ?>) def.get("function")).get("name").toString())
                .toList();

        assertThat(names).containsExactlyInAnyOrder(
                "get_account", "get_transaction", "get_account_transactions",
                "get_risk", "get_notification", "calculate_fee", "convert_currency"
        );
    }
}
