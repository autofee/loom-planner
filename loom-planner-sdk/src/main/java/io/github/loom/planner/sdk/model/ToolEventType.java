package io.github.loom.planner.sdk.model;

public enum ToolEventType {
    TOOL_SELECTED,
    TOOL_STARTED,
    TOOL_SUCCEEDED,
    TOOL_FAILED,
    TOOL_SKIPPED,
    TOOL_EXHAUSTED,
    HUMAN_APPROVAL_REQUIRED,
    HUMAN_APPROVED,
    HUMAN_REJECTED,
    HUMAN_INPUT_REQUIRED,
    PROPELLER_COMPLETED
}
