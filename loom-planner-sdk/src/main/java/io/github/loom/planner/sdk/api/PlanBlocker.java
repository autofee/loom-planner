package io.github.loom.planner.sdk.api;

import io.github.loom.planner.sdk.decision.PlanBlockerDecision;
import io.github.loom.planner.sdk.decision.PlanBlockerSnapshot;

public interface PlanBlocker<C> extends Progressor {

    PlanBlockerDecision check(C context, PlanBlockerSnapshot<C> snapshot);
}
