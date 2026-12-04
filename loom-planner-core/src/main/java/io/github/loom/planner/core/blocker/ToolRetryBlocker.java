package io.github.loom.planner.core.blocker;

import io.github.loom.planner.sdk.api.ToolBlocker;
import io.github.loom.planner.sdk.decision.ToolBlockerAction;
import io.github.loom.planner.sdk.decision.ToolBlockerDecision;
import io.github.loom.planner.sdk.decision.ToolBlockerSnapshot;
import io.github.loom.planner.sdk.model.ToolEvent;
import io.github.loom.planner.sdk.model.ToolEventType;

public class ToolRetryBlocker<C> implements ToolBlocker<C> {

    private final int maxAttempts;

    public ToolRetryBlocker(int maxAttempts) {
        this.maxAttempts = Math.max(1, maxAttempts);
    }

    @Override
    public String name() {
        return "ToolRetryBlocker";
    }

    @Override
    public int priority() {
        return 80;
    }

    @Override
    public ToolBlockerDecision check(C context, ToolBlockerSnapshot<C> snapshot, ToolEvent event) {
        if (event.type() == ToolEventType.TOOL_FAILED && snapshot.attempt() < maxAttempts) {
            return ToolBlockerDecision.of(
                    ToolBlockerAction.RETRY_TOOL,
                    "工具失败，第 " + (snapshot.attempt() + 1) + " 次重试"
            );
        }
        return ToolBlockerDecision.none();
    }
}
