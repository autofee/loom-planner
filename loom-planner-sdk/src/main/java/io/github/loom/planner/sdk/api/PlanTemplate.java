package io.github.loom.planner.sdk.api;

import io.github.loom.planner.sdk.model.Plan;

public interface PlanTemplate<C> extends Progressor {

    boolean matches(Plan<C> plan);

    Plan<C> build(Plan<C> plan, ToolRegistry<C> toolRegistry);
}
