package io.github.loom.planner.core.llm;

import io.github.loom.planner.core.config.LoomProperties;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OpenAiCompatibleLLMClientTest {

    @Test
    void shouldNotDuplicateChatCompletionsPath() {
        LoomProperties properties = new LoomProperties();
        properties.setLlmBaseUrl("https://api.deepseek.com/v1/chat/completions");

        OpenAiCompatibleLLMClient client =
                new OpenAiCompatibleLLMClient(properties, new LLMToolRegistry());

        assertEquals("https://api.deepseek.com/v1/chat/completions", client.endpoint());
    }

    @Test
    void shouldAppendChatCompletionsToBaseUrl() {
        LoomProperties properties = new LoomProperties();
        properties.setLlmBaseUrl("https://api.deepseek.com/v1");

        OpenAiCompatibleLLMClient client =
                new OpenAiCompatibleLLMClient(properties, new LLMToolRegistry());

        assertEquals("https://api.deepseek.com/v1/chat/completions", client.endpoint());
    }
}
