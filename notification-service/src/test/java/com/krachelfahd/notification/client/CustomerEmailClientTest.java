package com.krachelfahd.notification.client;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomerEmailClientTest {

    private HttpServer server;
    private CustomerEmailClient client;
    private final AtomicReference<String> accountBody = new AtomicReference<>("{}");
    private final AtomicReference<String> customerBody = new AtomicReference<>("{}");

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/accounts/", exchange -> {
            byte[] bytes = accountBody.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.createContext("/api/customers/", exchange -> {
            byte[] bytes = customerBody.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();
        client = new CustomerEmailClient("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void email_returnsCustomerEmailWhenAccountAndCustomerExist() {
        accountBody.set("{\"id\":\"ACC-1\",\"customerId\":42}");
        customerBody.set("{\"id\":42,\"email\":\"client@kbank.ma\"}");

        assertThat(client.email("ACC-1")).isEqualTo("client@kbank.ma");
    }

    @Test
    void email_throwsWhenCustomerIdMissing() {
        accountBody.set("{\"id\":\"ACC-1\"}");

        assertThatThrownBy(() -> client.email("ACC-1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Compte introuvable");
    }

    @Test
    void email_throwsWhenCustomerEmailBlank() {
        accountBody.set("{\"id\":\"ACC-1\",\"customerId\":42}");
        customerBody.set("{\"id\":42,\"email\":\"   \"}");

        assertThatThrownBy(() -> client.email("ACC-1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Adresse indisponible");
    }
}
