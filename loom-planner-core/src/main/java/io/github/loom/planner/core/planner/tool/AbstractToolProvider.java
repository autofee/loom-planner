package io.github.loom.planner.core.planner.tool;

import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.api.ToolProvider;

import java.util.List;
import java.util.Map;
import java.util.Set;

public abstract class AbstractToolProvider implements ToolProvider<Map<String, Object>> {

    private final String name;
    private final int priority;
    private final Set<String> tags;

    protected AbstractToolProvider(String name, int priority, Set<String> tags) {
        this.name = name;
        this.priority = priority;
        this.tags = Set.copyOf(tags);
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public int priority() {
        return priority;
    }

    public Set<String> tags() {
        return tags;
    }

    @Override
    public final List<Tool<Map<String, Object>>> getTools() {
        return tools();
    }

    protected abstract List<Tool<Map<String, Object>>> tools();
}
