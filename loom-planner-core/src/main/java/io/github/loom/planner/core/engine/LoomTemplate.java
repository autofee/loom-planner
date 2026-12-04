package io.github.loom.planner.core.engine;

import io.github.loom.planner.sdk.api.LoomEngine;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.RunResult;

import java.util.LinkedHashMap;
import java.util.Map;

public class LoomTemplate {

    private final LoomEngine<Map<String, Object>> engine;

    public LoomTemplate(LoomEngine<Map<String, Object>> engine) {
        this.engine = engine;
    }

    public RunResult execute(PlanRequest request) {
        return engine.execute(request, new LinkedHashMap<>(request.inputs()));
    }

    public RunResult execute(String goal, Map<String, Object> inputs) {
        return execute(PlanRequest.of(goal, inputs));
    }

    public RunResult resume(String runId) {
        return engine.resume(runId, Map.of());
    }

    public RunResult resume(String runId, Map<String, Object> context) {
        return engine.resume(runId, context);
    }

    public void markAnchor(String runId, String anchorId) {
        engine.markAnchor(runId, anchorId);
    }

    public RunResult rollbackToAnchor(String runId, String anchorId) {
        return engine.rollbackToAnchor(runId, anchorId);
    }
}
