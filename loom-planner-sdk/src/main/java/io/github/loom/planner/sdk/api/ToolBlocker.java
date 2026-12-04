package io.github.loom.planner.sdk.api;

import io.github.loom.planner.sdk.decision.ToolBlockerDecision;
import io.github.loom.planner.sdk.decision.ToolBlockerSnapshot;
import io.github.loom.planner.sdk.model.ToolEvent;

public interface ToolBlocker<C> extends Progressor {

    ToolBlockerDecision check(C context, ToolBlockerSnapshot<C> snapshot, ToolEvent event);
}
