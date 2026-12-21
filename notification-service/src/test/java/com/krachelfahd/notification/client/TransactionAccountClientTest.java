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

class TransactionAccountClientTest {

    private HttpServer server;
    private TransactionAccountClient client;
    private final AtomicReference<String> txBody = new AtomicReference<>("{}");

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/transactions/", exchange -> {
            byte[] bytes = txBody.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();
        client = new TransactionAccountClient("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void accountId_returnsAccountIdWhenPresent() {
        txBody.set("{\"id\":\"TXN-1\",\"accountId\":\"ACC-99\"}");

        assertThat(client.accountId("TXN-1")).isEqualTo("ACC-99");
    }

    @Test
    void accountId_throwsWhenAccountIdMissing() {
        txBody.set("{\"id\":\"TXN-1\"}");

        assertThatThrownBy(() -> client.accountId("TXN-1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Compte de transaction indisponible");
    }
}
