package io.github.loom.planner.core.planner.template;

import io.github.loom.graph.model.GraphDefinition;
import io.github.loom.planner.core.support.DefaultToolRegistry;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.api.ToolRegistry;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanInitPolicy;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.ToolResult;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GraphPlanTemplateTest {

    @Test
    void shouldBuildPlanSubtreeFromGraphDefinition() {
        ToolRegistry<Map<String, Object>> registry = new DefaultToolRegistry<>();
        registry.register(tool("tool.a"));
        registry.register(tool("tool.b"));

        GraphDefinition definition = GraphDefinition.builder("graph.test", "测试图", "entity", "input", "output")
                .goalPattern("图")
                .node(GraphDefinition.Node.of("a", "tool.a", "步骤A"))
                .node(GraphDefinition.Node.of("b", "tool.b", "步骤B").asTerminal())
                .edge("a", "b")
                .build();

        Plan<Map<String, Object>> source = Plan.undetermined(
                "使用图",
                PlanRequest.of("使用图", Map.of(), 0, 3),
                null,
                new java.util.LinkedHashMap<>(),
                null,
                PlanInitPolicy.none()
        );

        GraphPlanTemplate<Map<String, Object>> template = new GraphPlanTemplate<>(definition);
        assertTrue(template.matches(source));

        Plan<Map<String, Object>> built = template.build(source, registry);
        assertTrue(built.hasSubPlans());
        assertEquals(2, built.subPlans().size());
        assertEquals("步骤A", built.subPlans().get(0).name());
        assertEquals("步骤B", built.subPlans().get(1).name());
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
