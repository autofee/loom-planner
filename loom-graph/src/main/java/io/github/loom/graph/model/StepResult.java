package io.github.loom.graph.model;

public record StepResult<S>(
        String nodeId,
        S state,
        String nextNodeId,
        String nextHint,
        String transitionId,
        boolean terminal
) {
}
