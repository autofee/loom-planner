package io.github.loom.planner.sdk.model;

import java.time.Instant;
import java.util.Map;

public record TraceEvent(
        Instant timestamp,
        String type,
        String message,
        Map<String, Object> details
) {

    public static TraceEvent of(String type, String message, Map<String, Object> details) {
        return new TraceEvent(
                Instant.now(),
                type,
                message,
                details == null ? Map.of() : Map.copyOf(details)
        );
    }
}
