package io.github.loom.planner.core.llm;

import java.util.Map;

public interface LLMClient {

    boolean available();

    String chat(String systemPrompt, String userPrompt, Map<String, Object> context);

    default String chatWithoutTools(String systemPrompt, String userPrompt, Map<String, Object> context) {
        return chat(systemPrompt, userPrompt, context);
    }

    default String endpoint() {
        return "";
    }
}
