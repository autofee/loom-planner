package io.github.loom.planner.core.planner.builder;

import io.github.loom.planner.sdk.api.Propeller;
import io.github.loom.planner.sdk.api.PropellerBuilder;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.api.ToolRegistry;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.ToolExecutionMode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public abstract class AbstractPropellerBuilder implements PropellerBuilder<Map<String, Object>> {

    private final String name;
    private final int priority;
    private final Set<String> matchTags;
    private final Set<String> matchCapabilities;
    private final Set<String> matchToolNames;
    private final Set<String> toolTags;
    private final Set<String> toolCapabilities;
    private final List<String> toolNames;
    private final ToolExecutionMode executionMode;

    protected AbstractPropellerBuilder(
            String name,
            int priority,
            Set<String> matchTags,
            Set<String> matchCapabilities,
            Set<String> matchToolNames,
            Set<String> toolTags,
            Set<String> toolCapabilities,
            List<String> toolNames,
            ToolExecutionMode executionMode
    ) {
        this.name = name;
        this.priority = priority;
        this.matchTags = immutableSet(matchTags);
        this.matchCapabilities = immutableSet(matchCapabilities);
        this.matchToolNames = immutableSet(matchToolNames);
        this.toolTags = immutableSet(toolTags);
        this.toolCapabilities = immutableSet(toolCapabilities);
        this.toolNames = toolNames == null ? List.of() : List.copyOf(toolNames);
        this.executionMode = executionMode;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public int priority() {
        return priority;
    }

    public List<String> toolNames() {
        return toolNames;
    }

    public Set<String> toolTags() {
        return toolTags;
    }

    public Set<String> toolCapabilities() {
        return toolCapabilities;
    }

    public ToolExecutionMode executionMode() {
        return executionMode;
    }

    @Override
    public boolean matches(Plan<Map<String, Object>> plan) {
        String text = planText(plan).toLowerCase(Locale.ROOT);
        for (String tag : matchTags) {
            if (text.contains(tag.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        for (String capability : matchCapabilities) {
            if (text.contains(capability.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        for (String toolName : matchToolNames) {
            if (text.contains("@" + toolName.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    @Override
    public Propeller<Map<String, Object>> build(
            Plan<Map<String, Object>> plan,
            ToolRegistry<Map<String, Object>> toolRegistry
    ) {
        Map<String, Tool<Map<String, Object>>> selected = new LinkedHashMap<>();

        for (Tool<Map<String, Object>> tool : toolRegistry.resolve(plan)) {
            if (accept(tool)) {
                selected.putIfAbsent(tool.name(), tool);
            }
        }
        for (String toolName : toolNames) {
            for (Tool<Map<String, Object>> tool : toolRegistry.findByName(toolName)) {
                selected.putIfAbsent(tool.name(), tool);
            }
        }

        if (selected.isEmpty()) {
            return null;
        }

        List<Tool<Map<String, Object>>> tools = List.copyOf(selected.values());
        Set<String> propellerTags = new LinkedHashSet<>();
        propellerTags.addAll(matchTags);
        propellerTags.addAll(matchCapabilities);
        propellerTags.addAll(toolTags);
        propellerTags.addAll(toolCapabilities);

        return new Propeller<>() {
            @Override public String name() { return name; }
            @Override public String goal() { return plan.name(); }
            @Override public Set<String> tags() { return propellerTags; }
            @Override public List<Tool<Map<String, Object>>> pendingTools() { return tools; }
            @Override public ToolExecutionMode toolExecutionMode() { return executionMode; }
            @Override public float progressWeight() { return 1.0F; }
            @Override public int priority() { return priority; }
        };
    }

    private boolean accept(Tool<Map<String, Object>> tool) {
        boolean hasFilter = !toolTags.isEmpty() || !toolCapabilities.isEmpty() || !toolNames.isEmpty();
        if (!hasFilter) {
            return true;
        }
        if (toolNames.contains(tool.name())) {
            return true;
        }
        for (String tag : tool.tags()) {
            if (toolTags.contains(tag)) {
                return true;
            }
        }
        for (String capability : tool.capabilities()) {
            if (toolCapabilities.contains(capability)) {
                return true;
            }
        }
        return false;
    }

    private String planText(Plan<Map<String, Object>> plan) {
        StringBuilder text = new StringBuilder();
        text.append(plan.name()).append(' ').append(plan.request().masterGoal()).append(' ');
        for (Object value : plan.request().inputs().values()) {
            if (value != null && !(value instanceof List<?>)) {
                text.append(value).append(' ');
            }
        }
        return text.toString();
    }

    private static Set<String> immutableSet(Set<String> values) {
        return values == null ? Set.of() : Set.copyOf(values);
    }
}
