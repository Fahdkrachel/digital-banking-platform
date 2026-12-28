package com.krachelfahd.rag.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import java.net.http.HttpClient;
import java.time.Duration;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@Service
public class BankTools {
    private final RestClient accounts;
    private final RestClient transactions;
    private final RestClient fees;
    private final RestClient risks;
    private final RestClient notifications;
    private final ObjectMapper json;
    private final CircuitBreakerRegistry breakers;
    private final ServiceTokenProvider serviceTokens;

    @org.springframework.beans.factory.annotation.Autowired
    public BankTools(RestClient.Builder builder, ObjectMapper json,
            @Value("${bank.services.accounts}") String accounts,
            @Value("${bank.services.transactions}") String transactions,
            @Value("${bank.services.fees}") String fees,
            @Value("${bank.services.risks}") String risks,
            @Value("${bank.services.notifications}") String notifications,
            CircuitBreakerRegistry breakers, ServiceTokenProvider serviceTokens) {
        this.accounts = client(builder, accounts);
        this.transactions = client(builder, transactions);
        this.fees = client(builder, fees);
        this.risks = client(builder, risks);
        this.notifications = client(builder, notifications);
        this.json = json;
        this.breakers = breakers;
        this.serviceTokens = serviceTokens;
    }

    public BankTools(RestClient.Builder builder, ObjectMapper json,
            @Value("${bank.services.accounts}") String accounts,
            @Value("${bank.services.transactions}") String transactions,
            @Value("${bank.services.fees}") String fees,
            @Value("${bank.services.risks}") String risks,
            @Value("${bank.services.notifications}") String notifications,
            CircuitBreakerRegistry breakers) {
        this(builder, json, accounts, transactions, fees, risks, notifications, breakers, null);
    }

    @Tool(name="get_account", description="Lecture seule. Consulte solde, réservations, plafonds et statut d'un compte.")
    public String account(@ToolParam(description="Identifiant ACC du compte") String id) {
        return invoke("accountService", "account-service", () -> get(accounts, "/api/accounts/{id}", id, "account-service",
            "id", "type", "currency", "bookBalance", "availableBalance", "reservedAmount",
            "withdrawalLimit", "cardLimit", "transferLimit", "status"));
    }

    @Tool(name="get_transaction", description="Lecture seule. Consulte le statut et les détails d'une transaction.")
    public String transaction(@ToolParam(description="Identifiant TXN") String id) {
        return invoke("transactionService", "transaction-service", () -> get(transactions, "/api/transactions/{id}", id, "transaction-service",
            "id", "type", "accountId", "beneficiary", "amount", "currency", "fees",
            "status", "reason", "createdAt", "updatedAt"));
    }

    @Tool(name="get_account_transactions", description="Lecture seule. Consulte l'historique d'un compte.")
    public String accountTransactions(@ToolParam(description="Identifiant ACC") String accountId) {
        return invoke("transactionService", "transaction-service", () -> {
            JsonNode data = transactions.get().uri(uri -> uri.path("/api/transactions")
                .queryParam("accountId", accountId).build()).retrieve().body(JsonNode.class);
            return envelope("transaction-service", project(data, "id", "type", "amount", "currency",
                "fees", "status", "reason", "createdAt", "updatedAt"));
        });
    }

    @Tool(name="get_risk", description="Lecture seule. Consulte le score et le statut de revue K-Guard.")
    public String risk(@ToolParam(description="Identifiant TXN") String id) {
        return invoke("kguardService", "kguard-service", () -> get(risks, "/api/risks/{id}", id, "kguard-service", "transactionId", "score",
            "level", "reviewStatus", "signals", "createdAt", "reviewReason"));
    }

    @Tool(name="get_notification", description="Lecture seule. Consulte le statut d'une notification.")
    public String notification(@ToolParam(description="Identifiant de notification") String id) {
        return invoke("notificationService", "notification-service", () -> get(notifications, "/api/notifications/{id}", id, "notification-service",
            "id", "status", "attempts", "createdAt", "sentAt"));
    }

    @Tool(name="calculate_fee", description="Calcule des frais sans créer de transaction.")
    public String fee(@ToolParam(description="Type, par exemple NATIONAL_TRANSFER") String type,
                      @ToolParam(description="Montant positif") BigDecimal amount,
                      @ToolParam(description="MAD, EUR ou USD") String currency) {
        return invoke("feesFxService", "fees-fx-service", () -> post(fees, "/api/fees/calculate",
            Map.of("type", type, "amount", amount, "currency", currency), "fees-fx-service"));
    }

    @Tool(name="convert_currency", description="Calcule une conversion de devises sans mouvement de fonds.")
    public String convert(@ToolParam(description="Montant positif") BigDecimal amount,
                          @ToolParam(description="Devise source MAD, EUR ou USD") String from,
                          @ToolParam(description="Devise cible MAD, EUR ou USD") String to) {
        return invoke("feesFxService", "fees-fx-service", () -> post(fees, "/api/fx/convert",
            Map.of("amount", amount, "from", from, "to", to), "fees-fx-service"));
    }

    public List<Map<String, Object>> llmToolDefinitions() {
        return List.of(
            tool("get_account", "Consulter un compte et ses plafonds", Map.of(
                "id", parameter("string", "Identifiant ACC")), "id"),
            tool("get_transaction", "Consulter une transaction", Map.of(
                "id", parameter("string", "Identifiant TXN")), "id"),
            tool("get_account_transactions", "Consulter les transactions d'un compte", Map.of(
                "accountId", parameter("string", "Identifiant ACC")), "accountId"),
            tool("get_risk", "Consulter le score K-Guard", Map.of(
                "id", parameter("string", "Identifiant TXN")), "id"),
            tool("get_notification", "Consulter une notification", Map.of(
                "id", parameter("string", "Identifiant notification")), "id"),
            tool("calculate_fee", "Calculer des frais sans créer de transaction", Map.of(
                "type", parameter("string", "Type de frais, par exemple NATIONAL_TRANSFER"),
                "amount", parameter("number", "Montant"), "currency", parameter("string", "MAD, EUR ou USD")),
                "type", "amount", "currency"),
            tool("convert_currency", "Calculer une conversion sans mouvement de fonds", Map.of(
                "amount", parameter("number", "Montant"),
                "from", parameter("string", "Devise source MAD, EUR ou USD"),
                "to", parameter("string", "Devise cible MAD, EUR ou USD")), "amount", "from", "to")
        );
    }

    public String executeLlmTool(String name, String arguments) {
        try {
            JsonNode args = json.readTree(arguments);
            return switch (name) {
                case "get_account" -> account(required(args, "id"));
                case "get_transaction" -> transaction(required(args, "id"));
                case "get_account_transactions" -> accountTransactions(required(args, "accountId"));
                case "get_risk" -> risk(required(args, "id"));
                case "get_notification" -> notification(required(args, "id"));
                case "calculate_fee" -> fee(required(args, "type"),
                    new BigDecimal(required(args, "amount")), required(args, "currency"));
                case "convert_currency" -> convert(new BigDecimal(required(args, "amount")),
                    required(args, "from"), required(args, "to"));
                default -> unavailable("outil-inconnu", "CLOSED");
            };
        } catch (Exception exception) {
            return unavailable("outil", "CLOSED");
        }
    }

    private static String required(JsonNode args, String field) {
        JsonNode value = args.path(field);
        if (value.isMissingNode() || value.isNull() || value.asText().isBlank())
            throw new IllegalArgumentException("Paramètre requis");
        return value.asText();
    }

    private static Map<String, Object> parameter(String type, String description) {
        return Map.of("type", type, "description", description);
    }

    private static Map<String, Object> tool(String name, String description,
            Map<String, Object> properties, String... required) {
        return Map.of("type", "function", "function", Map.of(
            "name", name, "description", description,
            "parameters", Map.of("type", "object", "properties", properties, "required", required)));
    }
    private RestClient client(RestClient.Builder builder, String baseUrl) {
        var httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        var requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(3));
        return builder.clone().baseUrl(baseUrl).requestFactory(requestFactory).build();
    }

    private String invoke(String breakerName, String source, Supplier<String> operation) {
        CircuitBreaker breaker = breakers.circuitBreaker(breakerName);
        try {
            return CircuitBreaker.decorateSupplier(breaker, operation).get();
        } catch (RuntimeException exception) {
            return unavailable(source, breaker.getState().name());
        }
    }

    private String unavailable(String source, String state) {
        ObjectNode result = json.createObjectNode();
        result.put("service", source);
        result.put("available", false);
        result.put("circuitBreaker", state);
        result.put("message", "Service métier temporairement indisponible. Aucune donnée n'a été récupérée.");
        return result.toString();
    }

    private String get(RestClient client, String path, String id, String source, String... fields) {
        var request = client.get();
        if (serviceTokens != null) request.header("Authorization", "Bearer " + serviceTokens.token());
        JsonNode data = request.uri(path, id).retrieve().body(JsonNode.class);
        return envelope(source, project(data, fields));
    }

    private String post(RestClient client, String path, Object body, String source) {
        var request = client.post();
        if (serviceTokens != null) request.header("Authorization", "Bearer " + serviceTokens.token());
        JsonNode data = request.uri(path).body(body).retrieve().body(JsonNode.class);
        return envelope(source, data);
    }

    private JsonNode project(JsonNode data, String... fields) {
        if (data == null || data.isNull()) return json.nullNode();
        if (data.isArray()) {
            ArrayNode array = json.createArrayNode();
            data.forEach(item -> array.add(project(item, fields)));
            return array;
        }
        ObjectNode result = json.createObjectNode();
        for (String field : fields) if (data.has(field)) result.set(field, data.get(field));
        return result;
    }

    private String envelope(String source, JsonNode data) {
        ObjectNode result = json.createObjectNode();
        result.put("service", source);
        result.set("data", data == null ? json.nullNode() : data);
        return result.toString();
    }
}
