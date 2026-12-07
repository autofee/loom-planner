package io.github.loom.planner.core.tool;

import io.github.loom.graph.model.GraphDefinition;
import io.github.loom.planner.core.support.DefaultToolRegistry;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.api.ToolRegistry;
import io.github.loom.planner.sdk.model.ToolResult;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GraphToolTest {

    @Test
    void shouldExecuteGraphAsCompositeTool() {
        ToolRegistry<Map<String, Object>> registry = new DefaultToolRegistry<>();
        registry.register(tool("tool.a", "A", Map.of("stepA", true), 1.0F));
        registry.register(tool("tool.b", "B", Map.of("stepB", true), 2.0F));

        GraphDefinition definition = GraphDefinition.builder("graph.test", "测试图", "entity", "input", "output")
                .node(GraphDefinition.Node.of("a", "tool.a"))
                .node(GraphDefinition.Node.of("b", "tool.b").asTerminal())
                .edge("a", "b")
                .build();

        Map<String, Object> context = new LinkedHashMap<>();
        GraphTool<Map<String, Object>> graphTool = new GraphTool<>(definition, registry);
        ToolResult result = graphTool.execute(context, Map.of());

        assertTrue(result.success());
        assertEquals(3.0F, result.cost());
        assertEquals(true, context.get("stepA"));
        assertEquals(true, context.get("stepB"));
        assertTrue(result.output() instanceof Map<?, ?> output
                && "A".equals(output.get("a"))
                && "B".equals(output.get("b")));
    }

    private Tool<Map<String, Object>> tool(String name, String output, Map<String, Object> updates, float cost) {
        return new Tool<>() {
            @Override public String name() { return name; }
            @Override public Set<String> tags() { return Set.of("test"); }
            @Override public int priority() { return 0; }
            @Override public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
                return ToolResult.ok(name, output, updates, cost);
            }
        };
    }
}
