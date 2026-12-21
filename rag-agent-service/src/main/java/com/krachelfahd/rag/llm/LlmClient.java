package com.krachelfahd.rag.llm;

public interface LlmClient {
    boolean enabled();
    String answer(String prompt);
    String describe(String base64Png);
}