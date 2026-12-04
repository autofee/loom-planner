package io.github.loom.planner.core.blocker;

import io.github.loom.planner.sdk.api.PlanBlocker;
import io.github.loom.planner.sdk.decision.PlanBlockerAction;
import io.github.loom.planner.sdk.decision.PlanBlockerDecision;
import io.github.loom.planner.sdk.decision.PlanBlockerSnapshot;

public class PlanConfidenceGuard<C> implements PlanBlocker<C> {

    private final float minConfidence;

    public PlanConfidenceGuard(float minConfidence) {
        this.minConfidence = minConfidence;
    }

    @Override
    public String name() {
        return "PlanConfidenceGuard";
    }

    @Override
    public int priority() {
        return 70;
    }

    @Override
    public PlanBlockerDecision check(C context, PlanBlockerSnapshot<C> snapshot) {
        if (snapshot.pendingPlans().isEmpty()) {
            return PlanBlockerDecision.none();
        }
        float best = 0.0F;
        for (var plan : snapshot.pendingPlans()) {
            best = Math.max(best, plan.confidence());
        }
        if (best < minConfidence) {
            return PlanBlockerDecision.of(
                    PlanBlockerAction.STOP_PLAN,
                    "剩余子计划最高可信度 " + best + " 低于阈值 " + minConfidence
            );
        }
        return PlanBlockerDecision.none();
    }
}
