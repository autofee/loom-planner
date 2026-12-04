package io.github.loom.planner.core.blocker;

import io.github.loom.planner.sdk.api.ToolBlocker;
import io.github.loom.planner.sdk.decision.ToolBlockerAction;
import io.github.loom.planner.sdk.decision.ToolBlockerDecision;
import io.github.loom.planner.sdk.decision.ToolBlockerSnapshot;
import io.github.loom.planner.sdk.model.ToolEvent;
import io.github.loom.planner.sdk.model.ToolEventType;

public class ToolFallbackBlocker<C> implements ToolBlocker<C> {

    @Override
    public String name() {
        return "ToolFallbackBlocker";
    }

    @Override
    public int priority() {
        return 70;
    }

    @Override
    public ToolBlockerDecision check(C context, ToolBlockerSnapshot<C> snapshot, ToolEvent event) {
        if (event.type() == ToolEventType.TOOL_FAILED && snapshot.tools().size() > 1) {
            return ToolBlockerDecision.of(
                    ToolBlockerAction.FALLBACK_TOOL,
                    "工具失败，切换到下一个候选工具"
            );
        }
        return ToolBlockerDecision.none();
    }
}
