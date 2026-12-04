package io.github.loom.planner.sdk.api;

import io.github.loom.planner.sdk.model.ToolInteractionMode;
import io.github.loom.planner.sdk.model.ToolResult;

import java.util.Map;
import java.util.Set;

public interface Tool<C> extends Progressor {

    default Set<String> tags() {
        return Set.of();
    }

    default Set<String> capabilities() {
        return tags();
    }

    default String entity() {
        return name();
    }

    default String input() {
        return "params";
    }

    default String output() {
        return name();
    }

    default ToolInteractionMode interactionMode() {
        return ToolInteractionMode.AUTO;
    }

    ToolResult execute(C context, Map<String, Object> params);
}
