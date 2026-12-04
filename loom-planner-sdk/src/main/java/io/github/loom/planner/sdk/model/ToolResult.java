package io.github.loom.planner.sdk.model;

import java.util.Map;

public record ToolResult(
        boolean success,
        String toolId,
        Object output,
        String error,
        Map<String, Object> stateUpdates,
        float cost
) {

    public ToolResult {
        stateUpdates = stateUpdates == null ? Map.of() : Map.copyOf(stateUpdates);
    }

    public static ToolResult ok(String toolId, Object output, Map<String, Object> updates, float cost) {
        return new ToolResult(true, toolId, output, null, updates, cost);
    }

    public static ToolResult fail(String toolId, String error, float cost) {
        return new ToolResult(false, toolId, null, error, Map.of(), cost);
    }
}
