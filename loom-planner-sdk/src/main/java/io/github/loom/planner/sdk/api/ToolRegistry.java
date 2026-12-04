package io.github.loom.planner.sdk.api;

import io.github.loom.planner.sdk.model.Plan;

import java.util.List;

public interface ToolRegistry<C> {

    void register(Tool<C> tool);

    List<Tool<C>> findByTag(String tag);

    List<Tool<C>> findByName(String name);

    List<Tool<C>> findByCapability(String capability);

    List<Tool<C>> all();

    List<Tool<C>> resolve(Plan<C> plan);
}
