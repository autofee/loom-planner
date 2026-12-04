package io.github.loom.planner.sdk.api;

import io.github.loom.planner.sdk.decision.PlanBlockerDecision;
import io.github.loom.planner.sdk.decision.PlanBlockerSnapshot;

import java.util.List;

public interface PlanBlockerChain<C> {

    PlanBlockerDecision check(C context, PlanBlockerSnapshot<C> snapshot);

    List<PlanBlocker<C>> blockers();
}
