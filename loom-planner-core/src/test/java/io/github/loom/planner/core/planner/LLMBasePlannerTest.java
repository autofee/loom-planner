package io.github.loom.planner.core.planner;

import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.core.llm.LLMClient;
import io.github.loom.planner.core.llm.LLMPlanService;
import io.github.loom.planner.core.llm.LLMPromptLoader;
import io.github.loom.planner.core.support.DefaultToolRegistry;
import io.github.loom.planner.core.support.PropellerBuilderRegistry;
import io.github.loom.planner.core.support.PropellerFactory;
import io.github.loom.planner.core.support.RuleBasedConfidenceScorer;
import io.github.loom.planner.core.planner.template.DefaultPlanTemplateRegistry;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanInitPolicy;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.ToolResult;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LLMBasePlannerTest {

    @Test
    void shouldExpandPlanByLlmGeneratedTasks() {
        LoomProperties properties = new LoomProperties();
        properties.setLlmEnabled(true);

        DefaultToolRegistry<Map<String, Object>> tools = new DefaultToolRegistry<>();
        tools.register(tool("demo.tool"));

        LLMClient client = new LLMClient() {
            @Override public boolean available() { return true; }
            @Override public String chat(String systemPrompt, String userPrompt, Map<String, Object> context) {
                return "{\"tasks\":[{\"name\":\"LLM步骤\",\"goal\":\"完成LLM步骤\",\"toolName\":\"demo.tool\"}]}";
            }
        };

        LLMPlanService planService = new LLMPlanService(
                client,
                new LLMPromptLoader(properties),
                tools,
                properties
        );

        PropellerFactory<Map<String, Object>> factory =
                new PropellerFactory<>(new PropellerBuilderRegistry<>(), tools);

        LLMBasePlanner planner = new LLMBasePlanner(
                factory,
                new RuleBasedConfidenceScorer(),
                properties,
                new DefaultPlanTemplateRegistry<>(),
                planService
        );

        Plan<Map<String, Object>> source = planner.plan(
                PlanRequest.of("测试LLM规划", Map.of(), 0, 3),
                new LinkedHashMap<>()
        );

        List<Plan<Map<String, Object>>> children = planner.expand(source, 3);

        assertEquals(1, children.size());
        assertEquals("LLM步骤", children.get(0).name());
        assertEquals(PlanInitPolicy.of(0, 0).depth(), source.initPolicy().depth());
    }

    @Test
    void shouldAttachConstraintAndGoalIntentsFromLlmTask() {
        LoomProperties properties = new LoomProperties();
        properties.setLlmEnabled(true);

        DefaultToolRegistry<Map<String, Object>> tools = new DefaultToolRegistry<>();
        tools.register(tool("demo.tool"));

        String response = """
                {
                  "taskRelation": {
                    "dependency": "INDEPENDENT",
                    "schedule": "PARALLEL",
                    "failurePolicy": "CONTINUE_ALL"
                  },
                  "tasks": [
                    {
                      "name": "生成销售分析方案",
                      "goal": "使用现有内容按合适步骤统计后对比分析，加工成包含销售回顾、问题分析、处理方案等内容组成的方案",
                      "toolName": "demo.tool",
                      "dependsOn": ["用户输入"],
                      "constraintIntentGraph": [
                        {"name":"现有内容","action":"识别可用数据","goal":"从上下文中确认可用销售数据","dependsOn":["用户输入"]},
                        {"name":"已知数据","action":"按合适步骤统计后对比分析","goal":"得到差异和趋势变化","dependsOn":["现有内容"]}
                      ],
                      "goalIntents": [
                        {"name":"销售回顾","goal":"总结销售表现和关键变化","dependsOn":["已知数据"]},
                        {"name":"问题分析","goal":"识别异常和可能原因","dependsOn":["已知数据"]},
                        {"name":"处理方案","goal":"给出后续处理动作","dependsOn":["问题分析"]}
                      ]
                    }
                  ]
                }
                """;
        LLMClient client = new LLMClient() {
            @Override public boolean available() { return true; }
            @Override public String chat(String systemPrompt, String userPrompt, Map<String, Object> context) {
                return response;
            }
        };
        LLMPlanService planService = new LLMPlanService(
                client,
                new LLMPromptLoader(properties),
                tools,
                properties
        );
        LLMBasePlanner planner = new LLMBasePlanner(
                new PropellerFactory<>(new PropellerBuilderRegistry<>(), tools),
                new RuleBasedConfidenceScorer(),
                properties,
                new DefaultPlanTemplateRegistry<>(),
                planService
        );

        Plan<Map<String, Object>> source = planner.plan(
                PlanRequest.of("生成销售分析报告", Map.of(), 0, 3),
                new LinkedHashMap<>()
        );
        List<Plan<Map<String, Object>>> children = planner.expand(source, 3);

        assertEquals(Plan.SubPlansMode.Dependency.INDEPENDENT, source.subPlansMode().dependency());
        assertEquals(Plan.SubPlansMode.Schedule.PARALLEL, source.subPlansMode().schedule());
        assertEquals(Plan.SubPlansMode.FailurePolicy.CONTINUE_ALL, source.subPlansMode().failurePolicy());
        @SuppressWarnings("unchecked")
        List<String> dependsOn = (List<String>) children.get(0).request().inputs().get("llmDependsOn");
        assertEquals(List.of("用户输入"), dependsOn);
        assertEquals(2, children.get(0).supportIntents().size());
        assertEquals(3, children.get(0).goalIntents().size());
        assertTrue(children.get(0).supportIntents().get(1).requiredContextKeys().contains("现有内容"));
        assertTrue(children.get(0).goalIntents().get(2).requiredContextKeys().contains("问题分析"));
        assertEquals("销售回顾", children.get(0).goalIntents().get(0).name());
        assertEquals("处理方案", children.get(0).goalIntents().get(2).name());
    }

    private Tool<Map<String, Object>> tool(String name) {
        return new Tool<>() {
            @Override public String name() { return name; }
            @Override public Set<String> tags() { return Set.of("test"); }
            @Override public int priority() { return 0; }
            @Override public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
                return ToolResult.ok(name, name, Map.of(), 0.0F);
            }
        };
    }
}
