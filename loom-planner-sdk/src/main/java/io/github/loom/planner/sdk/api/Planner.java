package io.github.loom.planner.sdk.api;

import io.github.loom.planner.sdk.decision.PlanDecision;
import io.github.loom.planner.sdk.model.Metrics;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.StepResult;

import java.util.List;

public interface Planner<C> {

    Plan<C> plan(PlanRequest request, C context);

    List<Plan<C>> expand(Plan<C> plan, int count);

    PlanDecision<C> decide(Plan<C> plan, StepResult lastResult, C context, Metrics metrics);

    default void initializePendingPlans(Plan<C> plan, int depth, int count) {
        int safeDepth = Math.max(0, Math.min(3, depth));
        if (safeDepth == 0 || count <= 0 || plan.isDetermined()) {
            return;
        }
        if (plan.pendingPlans().isEmpty()) {
            List<Plan<C>> children = expand(plan, count);
            for (Plan<C> child : children) {
                child.setParentPlan(plan);
                plan.addPendingPlan(child);
            }
        }
        if (safeDepth > 1) {
            for (Plan<C> child : plan.pendingPlans()) {
                initializePendingPlans(child, safeDepth - 1, count);
            }
        }
    }

    default Plan<C> switchPlan(Plan<C> current, String planId) {
        return current.switchTo(planId);
    }

    default Plan<C> rollbackToAnchor(Plan<C> current, String anchorId) {
        return current.rollbackToAnchor(anchorId);
    }
}
