package io.github.loom.planner.core.llm;

import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.core.support.DefaultToolRegistry;
import io.github.loom.planner.sdk.api.Planner;
import io.github.loom.planner.sdk.decision.PlanDecision;
import io.github.loom.planner.sdk.model.Metrics;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanInitPolicy;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.StepResult;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class LLMPlanServicePromptTest {

    @Test
    void shouldUseDedicatedSystemPromptsForExpandIntentAndDecision() {
        LoomProperties properties = new LoomProperties();
        properties.setLlmEnabled(true);
        List<String> systemPrompts = new ArrayList<>();
        LLMClient client = new LLMClient() {
            @Override public boolean available() { return true; }
            @Override public String chat(String systemPrompt, String userPrompt, Map<String, Object> context) {
                systemPrompts.add(systemPrompt);
                if (systemPrompt.contains("意图提取器")) {
                    return "{\"intents\":[{\"name\":\"生成报告\",\"kind\":\"REPORT\","
                            + "\"deliverableType\":\"report\",\"proof\":\"reportValidation.passed\"}]}";
                }
                if (systemPrompt.contains("决策器")) {
                    return "{\"action\":\"NONE\",\"reason\":\"继续执行\"}";
                }
                return "{\"taskRelation\":{\"dependency\":\"INDEPENDENT\","
                        + "\"schedule\":\"SEQUENTIAL\",\"failurePolicy\":\"CONTINUE_ALL\"},"
                        + "\"tasks\":[{\"name\":\"步骤\",\"goal\":\"使用上下文生成报告\"}]}";
            }
        };
        LLMPlanService service = new LLMPlanService(
                client,
                new LLMPromptLoader(properties),
                new DefaultToolRegistry<>(),
                properties
        );
        Map<String, Object> context = new LinkedHashMap<>();
        Planner<Map<String, Object>> planner = planner();
        Plan<Map<String, Object>> plan = Plan.undetermined(
                "测试计划",
                PlanRequest.of("生成报告", Map.of(), 0, 3),
                planner,
                context,
                null,
                PlanInitPolicy.none()
        );

        service.extractIntents(plan.request(), context);
        assertTrue(systemPrompts.get(systemPrompts.size() - 1).contains("意图提取器"));

        service.decide(plan, StepResult.ok("ok", Map.of(), 0.0F), Metrics.empty());
        assertTrue(systemPrompts.get(systemPrompts.size() - 1).contains("决策器"));

        service.expand(plan, 1);
        assertTrue(systemPrompts.get(systemPrompts.size() - 1).contains("taskRelation"));
        assertTrue(systemPrompts.get(systemPrompts.size() - 1).contains("规划器"));
    }

    private Planner<Map<String, Object>> planner() {
        return new Planner<>() {
            @Override
            public Plan<Map<String, Object>> plan(PlanRequest request, Map<String, Object> context) {
                return Plan.undetermined(
                        request.masterGoal(), request, this, context, null, PlanInitPolicy.none()
                );
            }

            @Override
            public List<Plan<Map<String, Object>>> expand(Plan<Map<String, Object>> plan, int count) {
                return List.of();
            }

            @Override
            public PlanDecision<Map<String, Object>> decide(
                    Plan<Map<String, Object>> plan,
                    StepResult lastResult,
                    Map<String, Object> context,
                    Metrics metrics
            ) {
                return PlanDecision.none();
            }
        };
    }
}
