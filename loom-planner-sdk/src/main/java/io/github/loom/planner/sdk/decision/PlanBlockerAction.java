package io.github.loom.planner.sdk.decision;

public enum PlanBlockerAction {
    CONTINUE,
    SWITCH_PLAN,
    RESET_PLAN,
    STOP_PLAN,
    ROLLBACK,
    COMPLETE_WITH_DEVIATION,
    HALT_SYSTEM
}
