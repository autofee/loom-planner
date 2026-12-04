package io.github.loom.planner.sdk.api;

import java.util.Map;

public interface HumanInteractionGateway<C> {

    default boolean approve(C context, Tool<C> tool, Map<String, Object> params) {
        throw new UnsupportedOperationException("Human approval is not configured");
    }

    default Map<String, Object> requestInput(C context, Tool<C> tool, Map<String, Object> params) {
        throw new UnsupportedOperationException("Human input is not configured");
    }
}
