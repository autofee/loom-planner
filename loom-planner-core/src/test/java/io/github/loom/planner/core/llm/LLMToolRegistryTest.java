package io.github.loom.planner.core.llm;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LLMToolRegistryTest {

    @Test
    void shouldRegisterAndInvokeLlmTool() {
        LLMToolRegistry registry = new LLMToolRegistry();
        registry.register(new LLMTool() {
            @Override public String name() { return "echo"; }
            @Override public String description() { return "echo tool"; }
            @Override public Map<String, Object> inputSchema() { return Map.of("type", "object"); }
            @Override public String invoke(Map<String, Object> context, Map<String, Object> arguments) {
                return String.valueOf(arguments.get("text"));
            }
        });

        assertEquals(1, registry.definitions().size());
        assertTrue(registry.definitions().get(0).toString().contains("echo"));
        assertEquals("hello", registry.invoke("echo", Map.of(), "{\"text\":\"hello\"}"));
    }

    @Test
    void shouldSanitizeFunctionNameAndMapBackToTool() {
        LLMToolRegistry registry = new LLMToolRegistry();
        registry.register(new LLMTool() {
            @Override public String name() { return "file.create"; }
            @Override public String description() { return "create file"; }
            @Override public Map<String, Object> inputSchema() { return Map.of("type", "object"); }
            @Override public String invoke(Map<String, Object> context, Map<String, Object> arguments) {
                return "created";
            }
        });

        assertEquals("file_create", registry.externalName(registry.find("file.create")));
        assertEquals("created", registry.invoke("file_create", Map.of(), "{}"));
    }
}
