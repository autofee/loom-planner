package io.github.loom.planner.sdk.model;

import java.util.Map;

public record StepResult(
        boolean success,
        Object output,
        String error,
        Map<String, Object> stateUpdates,
        float cost
) {

    public StepResult {
        stateUpdates = stateUpdates == null ? Map.of() : Map.copyOf(stateUpdates);
    }

    public static StepResult ok(Object output, Map<String, Object> updates, float cost) {
        return new StepResult(true, output, null, updates, cost);
    }

    public static StepResult fail(String error, float cost) {
        return new StepResult(false, null, error, Map.of(), cost);
    }
}
