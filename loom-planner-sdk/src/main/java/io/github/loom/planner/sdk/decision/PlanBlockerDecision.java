package io.github.loom.planner.sdk.decision;

public record PlanBlockerDecision(
        boolean triggered,
        PlanBlockerAction action,
        String targetPlanId,
        String anchorId,
        float deviationPenalty,
        String reason
) {

    public static PlanBlockerDecision none() {
        return new PlanBlockerDecision(false, PlanBlockerAction.CONTINUE, null, null, 0.0F, "");
    }

    public static PlanBlockerDecision of(PlanBlockerAction action, String reason) {
        return new PlanBlockerDecision(true, action, null, null, 0.0F, reason);
    }

    public static PlanBlockerDecision switchPlan(String targetPlanId, String reason) {
        return new PlanBlockerDecision(true, PlanBlockerAction.SWITCH_PLAN, targetPlanId, null, 0.0F, reason);
    }

    public static PlanBlockerDecision rollback(String anchorId, String reason) {
        return new PlanBlockerDecision(true, PlanBlockerAction.ROLLBACK, null, anchorId, 0.0F, reason);
    }

    public static PlanBlockerDecision completeWithDeviation(float penalty, String reason) {
        return new PlanBlockerDecision(
                true, PlanBlockerAction.COMPLETE_WITH_DEVIATION, null, null, penalty, reason
        );
    }
}
