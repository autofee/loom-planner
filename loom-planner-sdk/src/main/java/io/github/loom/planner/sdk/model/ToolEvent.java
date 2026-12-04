package io.github.loom.planner.sdk.model;

import java.time.Instant;
import java.util.Map;

public record ToolEvent(
        Instant timestamp,
        ToolEventType type,
        String propellerName,
        String toolName,
        String detail,
        Map<String, Object> details
) {

    public static ToolEvent of(
            ToolEventType type,
            String propellerName,
            String toolName,
            String detail,
            Map<String, Object> details
    ) {
        return new ToolEvent(
                Instant.now(),
                type,
                propellerName,
                toolName,
                detail,
                details == null ? Map.of() : Map.copyOf(details)
        );
    }
}
