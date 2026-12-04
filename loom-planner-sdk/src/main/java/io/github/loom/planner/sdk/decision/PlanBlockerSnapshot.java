package io.github.loom.planner.sdk.decision;

import io.github.loom.planner.sdk.model.Metrics;
import io.github.loom.planner.sdk.model.Plan;

import java.util.List;

public record PlanBlockerSnapshot<C>(
        Plan<C> currentPlan,
        List<Plan<C>> pendingPlans,
        Metrics metrics,
        long elapsedMillis
) {
}
