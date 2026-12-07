package io.github.loom.planner.core.intent;

import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.core.llm.LLMClient;
import io.github.loom.planner.core.llm.LLMPlanService;
import io.github.loom.planner.core.llm.LLMPromptLoader;
import io.github.loom.planner.core.support.DefaultToolRegistry;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.intent.Intent;
import io.github.loom.planner.sdk.model.intent.IntentSet;
import io.github.loom.planner.sdk.model.intent.IntentSource;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IntentExtractorTest {

    private final RuleBasedIntentExtractor extractor = new RuleBasedIntentExtractor();

    @Test
    void shouldAlwaysExtractPrimaryReportIntent() {
        IntentSet intents = extractor.extract(
                PlanRequest.of("普通任务", Map.of(), 0, 3),
                new LinkedHashMap<>()
        );

        assertNotNull(intents.primary());
        assertEquals("生成报告", intents.primary().name());
        assertEquals("report", intents.primary().deliverable().type());
        assertTrue(intents.primary().deliverable().acceptanceCriteria()
                .contains("reportValidation.passed=true"));
        assertTrue(intents.wishes().isEmpty());
    }

    @Test
    void shouldExtractDeliverableIntentFromRule() {
        IntentSet intents = extractor.extract(
                PlanRequest.of("帮我发邮件给客户", Map.of(), 0, 3),
                new LinkedHashMap<>()
        );

        Intent email = intents.intents().stream()
                .filter(intent -> "intent.email".equals(intent.id()))
                .findFirst()
                .orElseThrow();

        assertEquals("mail.receipt", email.deliverable().type());
        assertEquals("context.mail.messageId", email.deliverable().proof());
        assertFalse(email.isWish());
    }

    @Test
    void shouldMarkUndeliverableIntentAsWish() {
        IntentSet intents = extractor.extract(
                PlanRequest.of("帮我实现财务自由", Map.of(), 0, 3),
                new LinkedHashMap<>()
        );

        assertFalse(intents.wishes().isEmpty());
        assertEquals("intent.wish", intents.wishes().get(0).id());
    }

    @Test
    void shouldExtractIntentsFromLlm() {
        LoomProperties properties = new LoomProperties();
        properties.setLlmEnabled(true);
        LLMClient client = new LLMClient() {
            @Override public boolean available() { return true; }
            @Override public String chat(String systemPrompt, String userPrompt, Map<String, Object> context) {
                return "{\"intents\":[{\"name\":\"查询销售库\",\"kind\":\"CONTEXT_ACQUISITION\","
                        + "\"deliverableType\":\"query.result\",\"proof\":\"context.query.rows\","
                        + "\"acceptanceCriteria\":[\"sql\",\"rows\"],\"confidence\":0.8}]}";
            }
        };
        LLMPlanService planService = new LLMPlanService(
                client,
                new LLMPromptLoader(properties),
                new DefaultToolRegistry<>(),
                properties
        );
        LLMIntentExtractor llmExtractor = new LLMIntentExtractor(planService);

        IntentSet intents = llmExtractor.extract(
                PlanRequest.of("分析销售数据", Map.of(), 0, 3),
                new LinkedHashMap<>()
        );

        assertEquals(1, intents.intents().size());
        assertEquals(IntentSource.LLM, intents.intents().get(0).source());
        assertEquals("query.result", intents.intents().get(0).deliverable().type());
    }
}
