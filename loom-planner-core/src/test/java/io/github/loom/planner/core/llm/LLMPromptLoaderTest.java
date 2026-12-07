package io.github.loom.planner.core.llm;

import io.github.loom.planner.core.config.LoomProperties;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LLMPromptLoaderTest {

    @Test
    void shouldLoadPromptsFromLlmYml() {
        LoomProperties properties = new LoomProperties();
        properties.setLlmConfig("classpath:llm.yml");

        LLMPromptLoader loader = new LLMPromptLoader(properties);

        assertTrue(loader.system("plan.system").contains("tasks"));
        assertTrue(loader.system("plan.system").contains("taskRelation"));
        assertTrue(loader.system("builder.system").contains("tools"));
        assertTrue(loader.system("template.system").contains("模板"));
        assertFalse(loader.keys().stream().anyMatch(key -> key.startsWith("system.")));
        assertTrue(loader.keys().contains("plan.system"));
        assertTrue(loader.keys().contains("plan.intent.system"));
        assertTrue(loader.keys().contains("plan.decision.system"));
        assertTrue(loader.keys().contains("tool.system"));
    }
}
