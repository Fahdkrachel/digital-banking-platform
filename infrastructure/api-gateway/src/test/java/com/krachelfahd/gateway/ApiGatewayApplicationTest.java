package com.krachelfahd.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "eureka.client.enabled=false",
                "spring.cloud.config.enabled=false"
        }
)
class ApiGatewayApplicationTest {

    @Autowired
    private RouteLocator routeLocator;

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void gatewayRoutes_areConfiguredForAllServicesAndOpenApi() {
        List<Route> routes = routeLocator.getRoutes().collectList().block();
        assertThat(routes).isNotNull().hasSize(12);

        Map<String, String> routeUris = routes.stream()
                .collect(Collectors.toMap(Route::getId, route -> route.getUri().toString()));

        assertThat(routeUris).containsAllEntriesOf(Map.ofEntries(
                Map.entry("account-service", "lb://account-service"),
                Map.entry("transaction-service", "lb://transaction-service"),
                Map.entry("fees-fx-service", "lb://fees-fx-service"),
                Map.entry("kguard-service", "lb://kguard-service"),
                Map.entry("notification-service", "lb://notification-service"),
                Map.entry("rag-agent-service", "lb://rag-agent-service"),
                Map.entry("account-service-openapi", "lb://account-service"),
                Map.entry("transaction-service-openapi", "lb://transaction-service"),
                Map.entry("fees-fx-service-openapi", "lb://fees-fx-service"),
                Map.entry("kguard-service-openapi", "lb://kguard-service"),
                Map.entry("notification-service-openapi", "lb://notification-service"),
                Map.entry("rag-agent-service-openapi", "lb://rag-agent-service")
        ));
    }

    @Test
    void actuatorHealth_returnsUp() {
        webTestClient.get()
                .uri("/actuator/health")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("UP");
    }

    @Test
    void swaggerConfig_exposesAllMicroserviceOpenApiUrls() {
        webTestClient.get()
                .uri("/v3/api-docs/swagger-config")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .value(body -> assertThat(body)
                        .contains("account-service")
                        .contains("/v3/api-docs/account-service")
                        .contains("transaction-service")
                        .contains("fees-fx-service")
                        .contains("kguard-service")
                        .contains("notification-service")
                        .contains("rag-agent-service"));
    }
}
