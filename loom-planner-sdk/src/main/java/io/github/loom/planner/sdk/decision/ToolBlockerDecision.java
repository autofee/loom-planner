package io.github.loom.planner.sdk.decision;

public record ToolBlockerDecision(boolean triggered, ToolBlockerAction action, String reason) {

    public static ToolBlockerDecision none() {
        return new ToolBlockerDecision(false, ToolBlockerAction.CONTINUE, "");
    }

    public static ToolBlockerDecision of(ToolBlockerAction action, String reason) {
        return new ToolBlockerDecision(true, action, reason);
    }
}
