package io.github.loom.planner.core.support;

import io.github.loom.planner.sdk.api.ToolBlocker;
import io.github.loom.planner.sdk.api.ToolBlockerChain;
import io.github.loom.planner.sdk.decision.ToolBlockerDecision;
import io.github.loom.planner.sdk.decision.ToolBlockerSnapshot;
import io.github.loom.planner.sdk.model.ToolEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class DefaultToolBlockerChain<C> implements ToolBlockerChain<C> {

    private final List<ToolBlocker<C>> blockers = new ArrayList<>();

    public DefaultToolBlockerChain(List<ToolBlocker<C>> blockers) {
        if (blockers != null) {
            blockers.forEach(this::add);
        }
    }

    public void add(ToolBlocker<C> blocker) {
        if (blocker == null) {
            return;
        }
        blockers.add(blocker);
        blockers.sort(Comparator.comparingInt(ToolBlocker<C>::priority).reversed());
    }

    @Override
    public ToolBlockerDecision check(C context, ToolBlockerSnapshot<C> snapshot, ToolEvent event) {
        for (ToolBlocker<C> blocker : blockers) {
            ToolBlockerDecision decision = blocker.check(context, snapshot, event);
            if (decision != null && decision.triggered()) {
                return decision;
            }
        }
        return ToolBlockerDecision.none();
    }

    @Override
    public List<ToolBlocker<C>> blockers() {
        return List.copyOf(blockers);
    }
}
