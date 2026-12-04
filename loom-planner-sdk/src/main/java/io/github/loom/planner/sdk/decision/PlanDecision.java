package io.github.loom.planner.sdk.decision;

import io.github.loom.planner.sdk.model.Plan;

import java.util.List;

public record PlanDecision<C>(
        PlanDecisionAction action,
        List<Plan<C>> expandPlans,
        String targetPlanId,
        String anchorId,
        String reason
) {

    public static <C> PlanDecision<C> none() {
        return new PlanDecision<>(PlanDecisionAction.NONE, List.of(), null, null, "继续执行");
    }

    public static <C> PlanDecision<C> expand(List<Plan<C>> plans, String reason) {
        return new PlanDecision<>(PlanDecisionAction.EXPAND, List.copyOf(plans), null, null, reason);
    }

    public static <C> PlanDecision<C> switchPlan(String targetPlanId, String reason) {
        return new PlanDecision<>(PlanDecisionAction.SWITCH_PLAN, List.of(), targetPlanId, null, reason);
    }

    public static <C> PlanDecision<C> resetPlan(String reason) {
        return new PlanDecision<>(PlanDecisionAction.RESET_PLAN, List.of(), null, null, reason);
    }

    public static <C> PlanDecision<C> stopPlan(String reason) {
        return new PlanDecision<>(PlanDecisionAction.STOP_PLAN, List.of(), null, null, reason);
    }

    public static <C> PlanDecision<C> rollback(String anchorId, String reason) {
        return new PlanDecision<>(PlanDecisionAction.ROLLBACK, List.of(), null, anchorId, reason);
    }
}
