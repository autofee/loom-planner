package io.github.loom.planner.sdk.api;

import io.github.loom.planner.sdk.model.Plan;

public interface PropellerBuilder<C> extends Progressor {

    default String entity() {
        return name();
    }

    default String input() {
        return "Plan";
    }

    default String output() {
        return "Propeller";
    }

    boolean matches(Plan<C> plan);

    Propeller<C> build(Plan<C> plan, ToolRegistry<C> toolRegistry);
}
