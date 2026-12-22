package com.krachelfahd.rag.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import java.math.BigDecimal;
import java.util.Map;

@Service
public class BankTools {
    private final RestClient accounts;
    private final RestClient transactions;
    private final RestClient fees;
    private final RestClient risks;
    private final RestClient notifications;
    private final ObjectMapper json;

    public BankTools(RestClient.Builder builder, ObjectMapper json,
            @Value("${bank.services.accounts}") String accounts,
            @Value("${bank.services.transactions}") String transactions,
            @Value("${bank.services.fees}") String fees,
            @Value("${bank.services.risks}") String risks,
            @Value("${bank.services.notifications}") String notifications) {
        this.accounts = builder.clone().baseUrl(accounts).build();
        this.transactions = builder.clone().baseUrl(transactions).build();
        this.fees = builder.clone().baseUrl(fees).build();
        this.risks = builder.clone().baseUrl(risks).build();
        this.notifications = builder.clone().baseUrl(notifications).build();
        this.json = json;
    }

    @Tool(name="get_account", description="Lecture seule. Consulte solde, réservations, plafonds et statut d'un compte.")
    public String account(@ToolParam(description="Identifiant ACC du compte") String id) {
        return get(accounts, "/api/accounts/{id}", id, "account-service",
            "id", "type", "currency", "bookBalance", "availableBalance", "reservedAmount",
            "withdrawalLimit", "cardLimit", "transferLimit", "status");
    }

    @Tool(name="get_transaction", description="Lecture seule. Consulte le statut et les détails d'une transaction.")
    public String transaction(@ToolParam(description="Identifiant TXN") String id) {
        return get(transactions, "/api/transactions/{id}", id, "transaction-service",
            "id", "type", "accountId", "beneficiary", "amount", "currency", "fees",
            "status", "reason", "createdAt", "updatedAt");
    }

    @Tool(name="get_account_transactions", description="Lecture seule. Consulte l'historique d'un compte.")
    public String accountTransactions(@ToolParam(description="Identifiant ACC") String accountId) {
        JsonNode data = transactions.get().uri(uri -> uri.path("/api/transactions")
            .queryParam("accountId", accountId).build()).retrieve().body(JsonNode.class);
        return envelope("transaction-service", project(data, "id", "type", "amount", "currency",
            "fees", "status", "reason", "createdAt", "updatedAt"));
    }

    @Tool(name="get_risk", description="Lecture seule. Consulte le score et le statut de revue K-Guard.")
    public String risk(@ToolParam(description="Identifiant TXN") String id) {
        return get(risks, "/api/risks/{id}", id, "kguard-service", "transactionId", "score",
            "level", "reviewStatus", "signals", "createdAt", "reviewReason");
    }

    @Tool(name="get_notification", description="Lecture seule. Consulte le statut d'une notification.")
    public String notification(@ToolParam(description="Identifiant de notification") String id) {
        return get(notifications, "/api/notifications/{id}", id, "notification-service",
            "id", "status", "attempts", "createdAt", "sentAt");
    }

    @Tool(name="calculate_fee", description="Calcule des frais sans créer de transaction.")
    public String fee(@ToolParam(description="Type, par exemple NATIONAL_TRANSFER") String type,
                      @ToolParam(description="Montant positif") BigDecimal amount,
                      @ToolParam(description="MAD, EUR ou USD") String currency) {
        return post(fees, "/api/fees/calculate",
            Map.of("type", type, "amount", amount, "currency", currency), "fees-fx-service");
    }

    @Tool(name="convert_currency", description="Calcule une conversion de devises sans mouvement de fonds.")
    public String convert(@ToolParam(description="Montant positif") BigDecimal amount,
                          @ToolParam(description="Devise source MAD, EUR ou USD") String from,
                          @ToolParam(description="Devise cible MAD, EUR ou USD") String to) {
        return post(fees, "/api/fx/convert",
            Map.of("amount", amount, "from", from, "to", to), "fees-fx-service");
    }

    private String get(RestClient client, String path, String id, String source, String... fields) {
        JsonNode data = client.get().uri(path, id).retrieve().body(JsonNode.class);
        return envelope(source, project(data, fields));
    }

    private String post(RestClient client, String path, Object body, String source) {
        JsonNode data = client.post().uri(path).body(body).retrieve().body(JsonNode.class);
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
