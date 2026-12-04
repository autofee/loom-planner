package io.github.loom.planner.sdk.api;

import io.github.loom.planner.sdk.decision.ToolBlockerDecision;
import io.github.loom.planner.sdk.decision.ToolBlockerSnapshot;
import io.github.loom.planner.sdk.model.ToolEvent;

import java.util.List;

public interface ToolBlockerChain<C> {

    ToolBlockerDecision check(C context, ToolBlockerSnapshot<C> snapshot, ToolEvent event);

    List<ToolBlocker<C>> blockers();
}
