package io.github.loom.demo.web;

import java.util.Map;

public record PromptTestRequest(
        String key,
        String userPrompt,
        Map<String, Object> context,
        String systemPrompt
) {
    public PromptTestRequest(String key, String userPrompt, Map<String, Object> context) {
        this(key, userPrompt, context, null);
    }
}
