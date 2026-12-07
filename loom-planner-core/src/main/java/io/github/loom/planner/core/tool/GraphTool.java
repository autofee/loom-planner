package io.github.loom.planner.core.tool;

import io.github.loom.graph.model.GraphDefinition;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.api.ToolRegistry;
import io.github.loom.planner.sdk.model.ToolResult;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class GraphTool<C> implements Tool<C> {

    private final GraphDefinition definition;
    private final ToolRegistry<C> toolRegistry;

    public GraphTool(GraphDefinition definition, ToolRegistry<C> toolRegistry) {
        if (definition == null) {
            throw new IllegalArgumentException("GraphDefinition must not be null");
        }
        this.definition = definition;
        this.toolRegistry = toolRegistry;
    }

    public GraphDefinition definition() {
        return definition;
    }

    @Override
    public String name() {
        return definition.id();
    }

    @Override
    public int priority() {
        return definition.priority();
    }

    @Override
    public String entity() {
        return definition.entity();
    }

    @Override
    public String input() {
        return definition.input();
    }

    @Override
    public String output() {
        return definition.output();
    }

    @Override
    public Set<String> tags() {
        Set<String> tags = new LinkedHashSet<>(definition.goalPatterns());
        tags.add("graph");
        tags.add(definition.entity());
        return tags;
    }

    @Override
    public Set<String> capabilities() {
        return tags();
    }

    @Override
    @SuppressWarnings("unchecked")
    public ToolResult execute(C context, Map<String, Object> params) {
        Map<String, Object> outputs = new LinkedHashMap<>();
        Map<String, Object> allUpdates = new LinkedHashMap<>();
        float totalCost = 0.0F;

        for (GraphDefinition.Node node : definition.topologicalOrder()) {
            List<Tool<C>> candidates = toolRegistry.findByName(node.toolName());
            if (candidates.isEmpty()) {
                return ToolResult.fail(
                        definition.id(),
                        "Graph node tool not found: " + node.toolName(),
                        totalCost
                );
            }

            Map<String, Object> nodeParams = new LinkedHashMap<>();
            if (params != null) {
                nodeParams.putAll(params);
            }
            nodeParams.putAll(node.params());

            ToolResult result = candidates.get(0).execute(context, nodeParams);
            totalCost += result.cost();
            allUpdates.putAll(result.stateUpdates());
            applyUpdates(context, result.stateUpdates());
            if (!result.success()) {
                return ToolResult.fail(
                        definition.id(),
                        "Graph node failed: " + node.id() + " -> " + result.error(),
                        totalCost
                );
            }
            outputs.put(node.id(), result.output());
        }

        return ToolResult.ok(definition.id(), Map.copyOf(outputs), Map.copyOf(allUpdates), totalCost);
    }

    @SuppressWarnings("unchecked")
    private void applyUpdates(C context, Map<String, Object> updates) {
        if (!updates.isEmpty() && context instanceof Map<?, ?> raw) {
            ((Map<String, Object>) raw).putAll(updates);
        }
    }
}
