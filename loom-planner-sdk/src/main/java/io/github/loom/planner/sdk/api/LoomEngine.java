package io.github.loom.planner.sdk.api;

import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.RunResult;

public interface LoomEngine<C> {

    RunResult execute(PlanRequest request, C context);

    RunResult resume(String runId, C context);

    default void markAnchor(String runId, String anchorId) {
        throw new UnsupportedOperationException("Anchor is not supported by this engine");
    }

    default RunResult rollbackToAnchor(String runId, String anchorId) {
        throw new UnsupportedOperationException("Anchor rollback is not supported by this engine");
    }
}
