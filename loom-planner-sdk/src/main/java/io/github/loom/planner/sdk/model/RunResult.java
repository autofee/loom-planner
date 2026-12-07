package io.github.loom.planner.sdk.model;

import io.github.loom.planner.sdk.model.context.ContextEntry;
import io.github.loom.planner.sdk.model.intent.IntentSet;
import io.github.loom.planner.sdk.model.report.ReportValidation;

import java.util.List;

public record RunResult<C>(
        String runId,
        Metrics metrics,
        String terminalReason,
        Object finalOutput,
        List<TraceEvent> trace,
        Plan<C> rootPlan,
        ReportValidation reportValidation,
        List<ContextEntry> contextEntries,
        IntentSet intents
) {

    public RunResult(
            String runId,
            Metrics metrics,
            String terminalReason,
            Object finalOutput,
            List<TraceEvent> trace,
            Plan<C> rootPlan
    ) {
        this(
                runId,
                metrics,
                terminalReason,
                finalOutput,
                trace,
                rootPlan,
                ReportValidation.notEvaluated(),
                List.of(),
                IntentSet.empty()
        );
    }

    public RunResult(
            String runId,
            Metrics metrics,
            String terminalReason,
            Object finalOutput,
            List<TraceEvent> trace,
            Plan<C> rootPlan,
            ReportValidation reportValidation
    ) {
        this(
                runId,
                metrics,
                terminalReason,
                finalOutput,
                trace,
                rootPlan,
                reportValidation,
                List.of(),
                IntentSet.empty()
        );
    }

    public RunResult(
            String runId,
            Metrics metrics,
            String terminalReason,
            Object finalOutput,
            List<TraceEvent> trace,
            Plan<C> rootPlan,
            ReportValidation reportValidation,
            List<ContextEntry> contextEntries
    ) {
        this(
                runId,
                metrics,
                terminalReason,
                finalOutput,
                trace,
                rootPlan,
                reportValidation,
                contextEntries,
                IntentSet.empty()
        );
    }

    public RunResult {
        trace = trace == null ? List.of() : List.copyOf(trace);
        reportValidation = reportValidation == null ? ReportValidation.notEvaluated() : reportValidation;
        contextEntries = contextEntries == null ? List.of() : List.copyOf(contextEntries);
        intents = intents == null ? IntentSet.empty() : intents;
    }
}
