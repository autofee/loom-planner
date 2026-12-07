package io.github.loom.demo.web;

import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.core.engine.LoomTemplate;
import io.github.loom.planner.core.llm.LLMClient;
import io.github.loom.planner.core.llm.LLMPlanService;
import io.github.loom.planner.core.llm.LLMPromptLoader;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LoomControllerPromptTest {

    @Test
    void shouldReturnErrorInsteadOfThrowingWhenLlmCallFails() {
        LoomTemplate loom = mock(LoomTemplate.class);
        PlannerSelection selection = mock(PlannerSelection.class);
        LoomProperties properties = new LoomProperties();
        LLMPlanService planService = mock(LLMPlanService.class);
        LLMClient client = mock(LLMClient.class);
        LLMPromptLoader promptLoader = mock(LLMPromptLoader.class);

        when(promptLoader.system("plan.system")).thenReturn("你是 Loom 规划器。");
        when(client.chatWithoutTools(anyString(), anyString(), anyMap()))
                .thenThrow(new IllegalStateException("LLM request failed: Connection reset"));

        LoomController controller = new LoomController(
                loom, selection, properties, planService, client, promptLoader
        );

        Map<String, Object> response = controller.promptChat(
                new PromptTestRequest("plan.system", "分析销售数据", Map.of())
        );

        assertEquals("", response.get("response"));
        assertTrue(String.valueOf(response.get("error")).contains("Connection reset"));
        assertEquals("你是 Loom 规划器。", response.get("systemPrompt"));
    }

    @Test
    void shouldUseTemporarySystemPromptWhenProvided() {
        LoomTemplate loom = mock(LoomTemplate.class);
        PlannerSelection selection = mock(PlannerSelection.class);
        LoomProperties properties = new LoomProperties();
        LLMPlanService planService = mock(LLMPlanService.class);
        LLMClient client = mock(LLMClient.class);
        LLMPromptLoader promptLoader = mock(LLMPromptLoader.class);

        when(promptLoader.system("plan.system")).thenReturn("原始提示词");
        when(client.chatWithoutTools(anyString(), anyString(), anyMap())).thenReturn("{}");

        LoomController controller = new LoomController(
                loom, selection, properties, planService, client, promptLoader
        );

        Map<String, Object> response = controller.promptChat(
                new PromptTestRequest("plan.system", "分析数据", Map.of(), "临时提示词")
        );

        assertEquals("临时提示词", response.get("systemPrompt"));
        assertEquals(true, response.get("systemPromptOverridden"));
        assertEquals("{}", response.get("response"));
    }
}
