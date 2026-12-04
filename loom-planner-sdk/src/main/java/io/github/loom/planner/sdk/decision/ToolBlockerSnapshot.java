package io.github.loom.planner.sdk.decision;

import io.github.loom.planner.sdk.api.Propeller;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.model.Metrics;

import java.util.List;

public record ToolBlockerSnapshot<C>(
        Propeller<C> propeller,
        List<Tool<C>> tools,
        int attempt,
        Metrics metrics
) {
}
