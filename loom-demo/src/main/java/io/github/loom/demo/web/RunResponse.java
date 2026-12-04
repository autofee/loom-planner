package io.github.loom.demo.web;

public record RunResponse(
        String runId,
        float completion,
        float deviation,
        float cost,
        String terminalReason,
        Object output,
        int traceSize
) {
}
