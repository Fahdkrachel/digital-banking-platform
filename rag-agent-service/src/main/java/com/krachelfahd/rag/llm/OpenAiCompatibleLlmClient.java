package com.krachelfahd.rag.llm;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import java.util.List;
import java.util.Map;

@Component
public class OpenAiCompatibleLlmClient implements LlmClient {
    private final RestClient client;
    private final String model;
    private final boolean enabled;
    private final String key;

    public OpenAiCompatibleLlmClient(@Value("${rag.llm.api-key}") String key,
                      @Value("${rag.llm.model}") String model,
                      @Value("${rag.cloud-enabled}") boolean enabled, @Value("${rag.llm.base-url}") String baseUrl) {
        this.key = key;
        this.model = model;
        this.enabled = enabled;
        this.client = RestClient.builder().baseUrl(baseUrl).build();
    }

    public boolean enabled() { return enabled && !key.isBlank(); }

    public String answer(String prompt) {
        return complete(List.of(Map.of("type", "text", "text", prompt)));
    }

    public String describe(String base64Png) {
        return complete(List.of(
            Map.of("type", "text", "text", "Décris précisément ce diagramme ou relevé en français. " +
                "Transcris les valeurs lisibles et les relations. Signale les éléments illisibles."),
            Map.of("type", "image_url", "image_url", Map.of("url", "data:image/png;base64," + base64Png))));
    }

    private String complete(List<Map<String, Object>> content) {
        if (!enabled()) throw new IllegalStateException("LLM non activé");
        Completion response = client.post().uri("/chat/completions")
            .header("Authorization", "Bearer " + key)
            .body(Map.of("model", model, "messages", List.of(Map.of("role", "user", "content", content)),
                         "temperature", 0.1, "max_completion_tokens", 1024))
            .retrieve().body(Completion.class);
        if (response == null || response.choices() == null || response.choices().isEmpty()
                || response.choices().getFirst().message() == null
                || response.choices().getFirst().message().content() == null)
            throw new IllegalStateException("Réponse LLM vide");
        return response.choices().getFirst().message().content();
    }

    public record Completion(List<Choice> choices) {}
    public record Choice(Message message) {}
    public record Message(String content) {}
}
