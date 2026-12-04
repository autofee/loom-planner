package io.github.loom.planner.core.planner.tool;

import io.github.loom.planner.sdk.model.ToolInteractionMode;
import io.github.loom.planner.sdk.model.ToolResult;

import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

public final class SimpleTool<C> extends AbstractTool<C> {

    private final BiFunction<C, Map<String, Object>, ToolResult> function;

    public SimpleTool(
            String name,
            Set<String> tags,
            Set<String> capabilities,
            ToolInteractionMode interactionMode,
            int priority,
            BiFunction<C, Map<String, Object>, ToolResult> function
    ) {
        super(name, tags, capabilities, interactionMode, priority);
        this.function = function;
    }

    @Override
    public ToolResult execute(C context, Map<String, Object> params) {
        return function.apply(context, params);
    }
}
