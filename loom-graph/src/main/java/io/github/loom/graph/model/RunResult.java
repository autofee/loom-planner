package io.github.loom.graph.model;

public record RunResult<S>(
        String startNodeId,
        String endNodeId,
        S state,
        int steps,
        String terminalReason
) {
}
