package com.krachelfahd.rag.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.web.client.RestClient;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class McpToolsConfigurationTest {

    @Test
    void bankReadTools_registersOnlyReadOnlyAndSimulationMcpTools() {
        BankTools bankTools = new BankTools(
                RestClient.builder(),
                new ObjectMapper(),
                "http://localhost:8081",
                "http://localhost:8082",
                "http://localhost:8083",
                "http://localhost:8084",
                "http://localhost:8085",
                CircuitBreakerRegistry.ofDefaults()
        );

        ToolCallbackProvider provider = new McpToolsConfiguration().bankReadTools(bankTools);
        List<String> toolNames = Arrays.stream(provider.getToolCallbacks())
                .map(cb -> cb.getToolDefinition().name())
                .toList();

        assertThat(toolNames).containsExactlyInAnyOrder(
                "get_account",
                "get_transaction",
                "get_account_transactions",
                "get_risk",
                "get_notification",
                "calculate_fee",
                "convert_currency"
        );
        assertThat(toolNames).noneMatch(name ->
                name.contains("create") || name.contains("complete")
                        || name.contains("cancel") || name.contains("reverse")
        );
    }
}
