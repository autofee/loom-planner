package io.github.loom.planner.core.planner;

import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.core.llm.LLMClient;
import io.github.loom.planner.core.llm.LLMPlanService;
import io.github.loom.planner.core.llm.LLMPromptLoader;
import io.github.loom.planner.core.planner.template.DefaultPlanTemplateRegistry;
import io.github.loom.planner.core.support.DefaultToolRegistry;
import io.github.loom.planner.core.support.PropellerBuilderRegistry;
import io.github.loom.planner.core.support.PropellerFactory;
import io.github.loom.planner.core.support.RuleBasedConfidenceScorer;
import io.github.loom.planner.sdk.api.Propeller;
import io.github.loom.planner.sdk.api.PropellerBuilder;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.api.ToolRegistry;
import io.github.loom.planner.sdk.decision.PlanDecision;
import io.github.loom.planner.sdk.decision.PlanDecisionAction;
import io.github.loom.planner.sdk.model.Metrics;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.StepResult;
import io.github.loom.planner.sdk.model.ToolResult;
import io.github.loom.planner.sdk.model.intent.IntentSet;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MainPlannerTest {

    @Test
    void shouldUseQuickRuleThenHoldbackWhenLlmIsUnavailable() {
        MainPlanner planner = mainPlanner(llmClient(false, ""));

        Map<String, Object> context = new LinkedHashMap<>();
        Plan<Map<String, Object>> root = planner.plan(
                PlanRequest.of("测试目标", Map.of(), 0, 3),
                context
        );
        List<Plan<Map<String, Object>>> children = planner.expand(root, 3);
        List<Plan<Map<String, Object>>> grandchildren = planner.expand(children.get(0), 3);

        IntentSet intents = (IntentSet) context.get(IntentSet.CONTEXT_KEY);
        assertNotNull(intents);
        assertNotNull(intents.primary());
        assertEquals(QuickRulePlanner.ROOT_PLAN_NAMES, children.stream().map(Plan::name).toList());
        assertEquals(3, grandchildren.size());
        assertTrue(grandchildren.stream().allMatch(
                plan -> plan.name().startsWith("BUILDER:test-propeller")
        ));
    }

    @Test
    void shouldUseLlmBeforeHoldbackForNonRootPlan() {
        MainPlanner planner = mainPlanner(llmClient(true,
                "{\"tasks\":[{\"name\":\"LLM步骤\",\"goal\":\"完成LLM步骤\",\"toolName\":\"demo.tool\"}]}"));

        Plan<Map<String, Object>> root = planner.plan(
                PlanRequest.of("测试目标", Map.of(), 0, 3),
                new LinkedHashMap<>()
        );
        Plan<Map<String, Object>> child = planner.expand(root, 3).get(0);
        List<Plan<Map<String, Object>>> grandchildren = planner.expand(child, 3);

        assertEquals(1, grandchildren.size());
        assertEquals("LLM步骤", grandchildren.get(0).name());
    }

    @Test
    void shouldUseLlmDecisionBeforeHoldbackDecision() {
        MainPlanner planner = mainPlanner(llmClient(true,
                "{\"action\":\"SWITCH_PLAN\",\"reason\":\"LLM决策\",\"targetPlanId\":\"target\"}"));

        Plan<Map<String, Object>> root = planner.plan(
                PlanRequest.of("测试目标", Map.of(), 0, 3),
                new LinkedHashMap<>()
        );
        PlanDecision<Map<String, Object>> decision = planner.decide(
                root,
                StepResult.fail("失败", 0.0F),
                new LinkedHashMap<>(),
                Metrics.empty()
        );

        assertEquals(PlanDecisionAction.SWITCH_PLAN, decision.action());
        assertEquals("target", decision.targetPlanId());
        assertEquals("LLM决策", decision.reason());
    }

    private MainPlanner mainPlanner(LLMClient client) {
        LoomProperties properties = new LoomProperties();
        properties.setLlmEnabled(true);

        DefaultToolRegistry<Map<String, Object>> tools = new DefaultToolRegistry<>();
        tools.register(tool("demo.tool"));
        PropellerFactory<Map<String, Object>> factory = new PropellerFactory<>(
                builderRegistry(), tools
        );
        LLMPlanService planService = new LLMPlanService(
                client,
                new LLMPromptLoader(properties),
                tools,
                properties
        );
        return new MainPlanner(
                factory,
                new RuleBasedConfidenceScorer(),
                properties,
                new DefaultPlanTemplateRegistry<>(),
                planService
        );
    }

    private PropellerBuilderRegistry<Map<String, Object>> builderRegistry() {
        PropellerBuilderRegistry<Map<String, Object>> builders = new PropellerBuilderRegistry<>();
        builders.register(new PropellerBuilder<>() {
            @Override public String name() { return "test-builder"; }
            @Override public int priority() { return 10; }
            @Override public boolean matches(Plan<Map<String, Object>> plan) { return true; }

            @Override
            public Propeller<Map<String, Object>> build(
                    Plan<Map<String, Object>> plan,
                    ToolRegistry<Map<String, Object>> toolRegistry
            ) {
                List<Tool<Map<String, Object>>> selected = toolRegistry.resolve(plan);
                if (selected.isEmpty()) {
                    return null;
                }
                return new Propeller<>() {
                    @Override public String name() { return "test-propeller"; }
                    @Override public String goal() { return plan.name(); }
                    @Override public Set<String> tags() { return Set.of("initial"); }
                    @Override public List<Tool<Map<String, Object>>> pendingTools() { return selected; }
                    @Override public float progressWeight() { return 1.0F; }
                    @Override public int priority() { return 10; }
                };
            }
        });
        return builders;
    }

    private LLMClient llmClient(boolean available, String response) {
        return new LLMClient() {
            @Override public boolean available() { return available; }
            @Override public String chat(String systemPrompt, String userPrompt, Map<String, Object> context) {
                return response;
            }
        };
    }

    private Tool<Map<String, Object>> tool(String name) {
        return new Tool<>() {
            @Override public String name() { return name; }
            @Override public Set<String> tags() { return Set.of("initial", "test"); }
            @Override public int priority() { return 0; }
            @Override public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
                return ToolResult.ok(name, name, Map.of(), 0.0F);
            }
        };
    }
}
