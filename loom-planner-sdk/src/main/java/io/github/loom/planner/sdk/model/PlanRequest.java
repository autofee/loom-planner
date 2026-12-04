package io.github.loom.planner.sdk.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record PlanRequest(String masterGoal, Map<String, Object> inputs, int depth, int topK) {

    public PlanRequest {
        inputs = inputs == null ? Map.of() : Map.copyOf(inputs);
    }

    public static PlanRequest of(String goal, Map<String, Object> inputs) {
        return new PlanRequest(goal, inputs, 0, 3);
    }

    public static PlanRequest of(String goal, Map<String, Object> inputs, int depth, int topK) {
        return new PlanRequest(goal, inputs, depth, topK);
    }

    public static PlanRequest of(String goal, Object context, int depth, int topK) {
        return new PlanRequest(goal, asInputs(context), depth, topK);
    }

    public PlanRequest withDepth(int nextDepth) {
        return new PlanRequest(masterGoal, inputs, nextDepth, topK);
    }

    public PlanRequest withFailureHistory(List<String> failures) {
        Map<String, Object> copy = new LinkedHashMap<>(inputs);
        copy.put("failureHistory", List.copyOf(failures));
        return new PlanRequest(masterGoal, copy, depth, topK);
    }

    private static Map<String, Object> asInputs(Object context) {
        if (!(context instanceof Map<?, ?> map)) {
            return Map.of();
        }
        Map<String, Object> inputs = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getKey() != null) {
                inputs.put(String.valueOf(entry.getKey()), entry.getValue());
            }
        }
        return inputs;
    }
}
