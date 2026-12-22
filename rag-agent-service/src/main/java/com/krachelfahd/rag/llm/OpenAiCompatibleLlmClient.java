package com.krachelfahd.rag.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

@Component
public class OpenAiCompatibleLlmClient implements LlmClient {
    private static final int MAX_TOOL_ROUNDS = 4;
    private final RestClient client;
    private final ObjectMapper json;
    private final String model;
    private final boolean enabled;
    private final String key;

    public OpenAiCompatibleLlmClient(@Value("${rag.llm.api-key}") String key,
                      @Value("${rag.llm.model}") String model,
                      @Value("${rag.cloud-enabled}") boolean enabled,
                      @Value("${rag.llm.base-url}") String baseUrl,
                      ObjectMapper json) {
        this.key = key;
        this.model = model;
        this.enabled = enabled;
        this.json = json;
        this.client = RestClient.builder().baseUrl(baseUrl).build();
    }

    @Override public boolean enabled() { return enabled && !key.isBlank(); }

    @Override public String answer(String prompt) {
        return answerWithTools(prompt, List.of(), call -> "Outil non disponible.");
    }

    @Override
    public String answerWithTools(String prompt, List<Map<String, Object>> tools,
                                  Function<ToolCall, String> toolExecutor) {
        if (!enabled()) throw new IllegalStateException("LLM non activé");
        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content",
            "Réponds en français à partir du contexte et des résultats d'outils. " +
            "Cite les sources du document. Les outils sont en lecture seule ou calculent des estimations. " +
            "Ne prétends pas qu'une donnée a été vérifiée si un outil est indisponible. " +
            "Quand la question contient un identifiant de compte ACC ou de transaction TXN, " +
            "appelle l'outil correspondant avec cet identifiant exactement tel qu'il est écrit. " +
            "Ne rejette jamais un identifiant à cause d'un format d'exemple trouvé dans le document. " +
            "Le microservice métier confirme si cet identifiant existe. " +
            "Ne demande jamais à un outil de modifier ou d'exécuter une opération bancaire."));
        messages.add(Map.of("role", "user", "content", prompt));

        for (int round = 0; round <= MAX_TOOL_ROUNDS; round++) {
            JsonNode message = completion(messages, tools);
            JsonNode calls = message.path("tool_calls");
            if (!calls.isArray() || calls.isEmpty()) {
                String answer = message.path("content").asText("");
                if (!answer.isBlank()) return answer;
                throw new IllegalStateException("Réponse LLM vide");
            }
            if (round == MAX_TOOL_ROUNDS)
                throw new IllegalStateException("Nombre maximal d'appels d'outils atteint");

            messages.add(json.convertValue(message, json.getTypeFactory()
                .constructMapType(Map.class, String.class, Object.class)));
            for (JsonNode call : calls) {
                String id = call.path("id").asText();
                String name = call.path("function").path("name").asText();
                String arguments = call.path("function").path("arguments").asText("{}");
                String result;
                try {
                    result = toolExecutor.apply(new ToolCall(id, name, arguments));
                } catch (RuntimeException error) {
                    result = "{\"available\":false,\"message\":\"Outil indisponible.\"}";
                }
                messages.add(Map.of("role", "tool", "tool_call_id", id, "content", result));
            }
        }
        throw new IllegalStateException("Réponse LLM indisponible");
    }

    @Override public String describe(String base64Png) {
        return complete(List.of(
            Map.of("type", "text", "text", "Décris précisément ce diagramme ou relevé en français. " +
                "Transcris les valeurs lisibles et les relations. Signale les éléments illisibles."),
            Map.of("type", "image_url", "image_url", Map.of("url", "data:image/png;base64," + base64Png))),
            List.of());
    }

    private JsonNode completion(List<Map<String, Object>> messages, List<Map<String, Object>> tools) {
        var request = new java.util.LinkedHashMap<String, Object>();
        request.put("model", model);
        request.put("messages", messages);
        request.put("temperature", 0.1);
        request.put("max_completion_tokens", 1024);
        if (!tools.isEmpty()) {
            request.put("tools", tools);
            request.put("tool_choice", "auto");
        }
        JsonNode response = client.post().uri("/chat/completions")
            .header("Authorization", "Bearer " + key).body(request).retrieve().body(JsonNode.class);
        JsonNode message = response == null ? null : response.path("choices").path(0).path("message");
        if (message == null || message.isMissingNode() || message.isNull())
            throw new IllegalStateException("Réponse LLM vide");
        return message;
    }

    private String complete(List<Map<String, Object>> content, List<Map<String, Object>> tools) {
        List<Map<String, Object>> messages = List.of(Map.of("role", "user", "content", content));
        JsonNode message = completion(messages, tools);
        return message.path("content").asText("");
    }
}
