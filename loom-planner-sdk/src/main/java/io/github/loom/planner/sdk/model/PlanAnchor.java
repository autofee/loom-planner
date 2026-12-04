package io.github.loom.planner.sdk.model;

import java.time.Instant;

public record PlanAnchor(
        String id,
        String planId,
        int depth,
        int currentIndex,
        Instant createdAt
) {
}
