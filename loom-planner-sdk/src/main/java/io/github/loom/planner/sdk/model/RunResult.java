package io.github.loom.planner.sdk.model;

import java.util.List;

public record RunResult(
        String runId,
        Metrics metrics,
        String terminalReason,
        Object finalOutput,
        List<TraceEvent> trace
) {

    public RunResult {
        trace = trace == null ? List.of() : List.copyOf(trace);
    }
}
