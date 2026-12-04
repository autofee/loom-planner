package io.github.loom.planner.core.blocker;

import io.github.loom.planner.sdk.api.PlanBlocker;
import io.github.loom.planner.sdk.decision.PlanBlockerAction;
import io.github.loom.planner.sdk.decision.PlanBlockerDecision;
import io.github.loom.planner.sdk.decision.PlanBlockerSnapshot;

public class PlanErrorLimitBlocker<C> implements PlanBlocker<C> {

    private final int maxFailures;

    public PlanErrorLimitBlocker(int maxFailures) {
        this.maxFailures = maxFailures;
    }

    @Override
    public String name() {
        return "PlanErrorLimitBlocker";
    }

    @Override
    public int priority() {
        return 60;
    }

    @Override
    public PlanBlockerDecision check(C context, PlanBlockerSnapshot<C> snapshot) {
        if (snapshot.metrics().failureCount() >= maxFailures) {
            return PlanBlockerDecision.of(
                    PlanBlockerAction.RESET_PLAN,
                    "失败次数 " + snapshot.metrics().failureCount() + " 达到上限 " + maxFailures
            );
        }
        return PlanBlockerDecision.none();
    }
}
