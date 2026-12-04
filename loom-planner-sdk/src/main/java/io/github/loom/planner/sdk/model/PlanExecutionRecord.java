package io.github.loom.planner.sdk.model;

import java.time.Instant;

public record PlanExecutionRecord<C>(
        Instant timestamp,
        String planId,
        int depth,
        String action,
        String detail,
        Metrics metrics
) {
}
