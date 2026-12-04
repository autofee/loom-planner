package io.github.loom.planner.core.support;

import io.github.loom.planner.sdk.api.HumanInteractionGateway;
import io.github.loom.planner.sdk.api.Tool;

import java.util.Map;

public class NoOpHumanInteractionGateway<C> implements HumanInteractionGateway<C> {

    @Override
    public boolean approve(C context, Tool<C> tool, Map<String, Object> params) {
        return false;
    }

    @Override
    public Map<String, Object> requestInput(C context, Tool<C> tool, Map<String, Object> params) {
        return Map.of();
    }
}
