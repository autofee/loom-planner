package io.github.loom.planner.core.blocker;

import io.github.loom.planner.sdk.api.PlanBlocker;
import io.github.loom.planner.sdk.decision.PlanBlockerAction;
import io.github.loom.planner.sdk.decision.PlanBlockerDecision;
import io.github.loom.planner.sdk.decision.PlanBlockerSnapshot;

public class PlanTimeoutBlocker<C> implements PlanBlocker<C> {

    private final long maxElapsedMs;

    public PlanTimeoutBlocker(long maxElapsedMs) {
        this.maxElapsedMs = maxElapsedMs;
    }

    @Override
    public String name() {
        return "PlanTimeoutBlocker";
    }

    @Override
    public int priority() {
        return 90;
    }

    @Override
    public PlanBlockerDecision check(C context, PlanBlockerSnapshot<C> snapshot) {
        if (snapshot.elapsedMillis() > maxElapsedMs) {
            return PlanBlockerDecision.of(
                    PlanBlockerAction.HALT_SYSTEM,
                    "执行耗时 " + snapshot.elapsedMillis() + "ms 超过上限 " + maxElapsedMs + "ms"
            );
        }
        return PlanBlockerDecision.none();
    }
}
