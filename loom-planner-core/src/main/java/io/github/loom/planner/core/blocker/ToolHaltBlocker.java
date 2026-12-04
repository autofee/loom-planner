package io.github.loom.planner.core.blocker;

import io.github.loom.planner.sdk.api.ToolBlocker;
import io.github.loom.planner.sdk.decision.ToolBlockerAction;
import io.github.loom.planner.sdk.decision.ToolBlockerDecision;
import io.github.loom.planner.sdk.decision.ToolBlockerSnapshot;
import io.github.loom.planner.sdk.model.ToolEvent;
import io.github.loom.planner.sdk.model.ToolEventType;

public class ToolHaltBlocker<C> implements ToolBlocker<C> {

    @Override
    public String name() {
        return "ToolHaltBlocker";
    }

    @Override
    public int priority() {
        return 90;
    }

    @Override
    public ToolBlockerDecision check(C context, ToolBlockerSnapshot<C> snapshot, ToolEvent event) {
        if (event.type() == ToolEventType.TOOL_EXHAUSTED) {
            return ToolBlockerDecision.of(
                    ToolBlockerAction.HALT_TOOL,
                    "所有候选工具均已失败，终止推进器"
            );
        }
        return ToolBlockerDecision.none();
    }
}
