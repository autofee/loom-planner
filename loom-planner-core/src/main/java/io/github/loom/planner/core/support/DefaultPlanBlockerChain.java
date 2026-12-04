package io.github.loom.planner.core.support;

import io.github.loom.planner.sdk.api.PlanBlocker;
import io.github.loom.planner.sdk.api.PlanBlockerChain;
import io.github.loom.planner.sdk.decision.PlanBlockerDecision;
import io.github.loom.planner.sdk.decision.PlanBlockerSnapshot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class DefaultPlanBlockerChain<C> implements PlanBlockerChain<C> {

    private final List<PlanBlocker<C>> blockers = new ArrayList<>();

    public DefaultPlanBlockerChain(List<PlanBlocker<C>> blockers) {
        if (blockers != null) {
            blockers.forEach(this::add);
        }
    }

    public void add(PlanBlocker<C> blocker) {
        if (blocker == null) {
            return;
        }
        blockers.add(blocker);
        blockers.sort(Comparator.comparingInt(PlanBlocker<C>::priority).reversed());
    }

    @Override
    public PlanBlockerDecision check(C context, PlanBlockerSnapshot<C> snapshot) {
        for (PlanBlocker<C> blocker : blockers) {
            PlanBlockerDecision decision = blocker.check(context, snapshot);
            if (decision != null && decision.triggered()) {
                return decision;
            }
        }
        return PlanBlockerDecision.none();
    }

    @Override
    public List<PlanBlocker<C>> blockers() {
        return List.copyOf(blockers);
    }
}
