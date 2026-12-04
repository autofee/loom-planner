package io.github.loom.planner.core.engine;

import io.github.loom.planner.sdk.model.Plan;

import java.util.LinkedHashMap;
import java.util.Map;

public record EngineCheckpoint(
        String runId,
        Plan<Map<String, Object>> plan,
        Map<String, Object> context,
        int replanCount
) {

    public EngineCheckpoint {
        context = context == null ? Map.of() : new LinkedHashMap<>(context);
    }
}
