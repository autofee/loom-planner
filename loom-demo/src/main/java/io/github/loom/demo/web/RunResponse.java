package io.github.loom.demo.web;

import io.github.loom.planner.sdk.model.TraceEvent;
import io.github.loom.planner.sdk.model.context.ContextEntry;
import io.github.loom.planner.sdk.model.intent.IntentSet;
import io.github.loom.planner.sdk.model.report.ReportValidation;

import java.util.List;
import java.util.Map;

public record RunResponse(
        String runId,
        String planner,
        float completion,
        float deviation,
        float cost,
        String terminalReason,
        Object output,
        int traceSize,
        Map<String, Object> planTree,
        List<TraceEvent> trace,
        ReportValidation reportValidation,
        List<ContextEntry> contextEntries,
        IntentSet intents
) {
}
