package io.github.loom.planner.core.blocker;

import io.github.loom.planner.sdk.api.PlanBlocker;
import io.github.loom.planner.sdk.decision.PlanBlockerAction;
import io.github.loom.planner.sdk.decision.PlanBlockerDecision;
import io.github.loom.planner.sdk.decision.PlanBlockerSnapshot;

public class PlanResourceGuard<C> implements PlanBlocker<C> {

    private final float maxCost;

    public PlanResourceGuard(float maxCost) {
        this.maxCost = maxCost;
    }

    @Override
    public String name() {
        return "PlanResourceGuard";
    }

    @Override
    public int priority() {
        return 100;
    }

    @Override
    public PlanBlockerDecision check(C context, PlanBlockerSnapshot<C> snapshot) {
        float cost = snapshot.metrics().totalCost();
        if (cost >= maxCost) {
            return PlanBlockerDecision.of(
                    PlanBlockerAction.HALT_SYSTEM,
                    "累计成本 " + cost + " 达到上限 " + maxCost
            );
        }
        return PlanBlockerDecision.none();
    }
}
