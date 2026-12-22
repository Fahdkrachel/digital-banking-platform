package com.krachelfahd.rag.llm;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

public interface LlmClient {
    boolean enabled();
    String answer(String prompt);
    String answerWithTools(String prompt, List<Map<String, Object>> tools,
                           Function<ToolCall, String> toolExecutor);
    String describe(String base64Png);
    record ToolCall(String id, String name, String arguments) {}
}
