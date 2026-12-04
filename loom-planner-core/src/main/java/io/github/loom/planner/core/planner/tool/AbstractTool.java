package io.github.loom.planner.core.planner.tool;

import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.model.ToolInteractionMode;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public abstract class AbstractTool<C> implements Tool<C> {

    private final String name;
    private final Set<String> tags;
    private final Set<String> capabilities;
    private final ToolInteractionMode interactionMode;
    private final int priority;

    protected AbstractTool(
            String name,
            Set<String> tags,
            Set<String> capabilities,
            ToolInteractionMode interactionMode,
            int priority
    ) {
        this.name = name;
        Set<String> allTags = new LinkedHashSet<>(tags);
        allTags.addAll(capabilities);
        this.tags = Set.copyOf(allTags);
        this.capabilities = Set.copyOf(capabilities);
        this.interactionMode = interactionMode;
        this.priority = priority;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public Set<String> tags() {
        return tags;
    }

    @Override
    public Set<String> capabilities() {
        return capabilities;
    }

    @Override
    public ToolInteractionMode interactionMode() {
        return interactionMode;
    }

    @Override
    public int priority() {
        return priority;
    }

    protected Object value(C context, Map<String, Object> params, String key) {
        if (params.containsKey(key)) {
            return params.get(key);
        }
        if (context instanceof Map<?, ?> map) {
            return map.get(key);
        }
        return null;
    }

    protected String string(C context, Map<String, Object> params, String key, String defaultValue) {
        Object raw = value(context, params, key);
        return raw == null ? defaultValue : String.valueOf(raw);
    }

    protected boolean bool(C context, Map<String, Object> params, String key, boolean defaultValue) {
        Object raw = value(context, params, key);
        return raw instanceof Boolean value ? value : defaultValue;
    }

    protected <T> T service(C context, String key, Class<T> type) {
        if (context instanceof Map<?, ?> map && type.isInstance(map.get(key))) {
            return type.cast(map.get(key));
        }
        return null;
    }
}
