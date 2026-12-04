package io.github.loom.planner.sdk.api;

import io.github.loom.planner.sdk.model.Plan;

import java.util.List;

public interface PlanTemplateRegistry<C> {

    void register(PlanTemplate<C> template);

    PlanTemplate<C> findMatching(Plan<C> plan);

    List<PlanTemplate<C>> all();
}
