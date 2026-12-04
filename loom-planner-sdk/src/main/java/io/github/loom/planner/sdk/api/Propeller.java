package io.github.loom.planner.sdk.api;

import io.github.loom.planner.sdk.model.ToolExecutionMode;

import java.util.List;
import java.util.Map;
import java.util.Set;

public interface Propeller<C> extends Progressor {

    String goal();

    default String entity() {
        return name();
    }

    default String input() {
        return "context";
    }

    default String output() {
        return goal();
    }

    default Set<String> tags() {
        return Set.of();
    }

    List<Tool<C>> pendingTools();

    default Map<String, Object> buildToolParams(C context) {
        return Map.of();
    }

    default ToolExecutionMode toolExecutionMode() {
        return ToolExecutionMode.FIRST_SUCCESS;
    }

    default float progressWeight() {
        return 0.2F;
    }

    default float deviationCost() {
        return 0.0F;
    }
}
