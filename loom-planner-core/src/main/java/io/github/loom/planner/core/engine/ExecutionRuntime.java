package io.github.loom.planner.core.engine;

import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.sdk.api.HumanInteractionGateway;
import io.github.loom.planner.sdk.api.Propeller;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.api.ToolBlockerChain;
import io.github.loom.planner.sdk.api.TraceListener;
import io.github.loom.planner.sdk.decision.ToolBlockerDecision;
import io.github.loom.planner.sdk.decision.ToolBlockerSnapshot;
import io.github.loom.planner.sdk.model.Metrics;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.StepResult;
import io.github.loom.planner.sdk.model.ToolEvent;
import io.github.loom.planner.sdk.model.ToolEventType;
import io.github.loom.planner.sdk.model.ToolExecutionMode;
import io.github.loom.planner.sdk.model.ToolInteractionMode;
import io.github.loom.planner.sdk.model.ToolResult;
import io.github.loom.planner.sdk.model.TraceEvent;
import io.github.loom.planner.sdk.model.context.ContextLedger;
import io.github.loom.planner.sdk.model.report.Evidence;
import io.github.loom.planner.sdk.model.report.EvidenceLedger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ExecutionRuntime<C> {

    private final ToolBlockerChain<C> blockerChain;
    private final HumanInteractionGateway<C> humanGateway;
    private final LoomProperties properties;
    private final List<TraceListener> listeners;

    public ExecutionRuntime(
            ToolBlockerChain<C> blockerChain,
            HumanInteractionGateway<C> humanGateway,
            LoomProperties properties,
            List<TraceListener> listeners
    ) {
        this.blockerChain = blockerChain;
        this.humanGateway = humanGateway;
        this.properties = properties;
        this.listeners = listeners == null ? List.of() : List.copyOf(listeners);
    }

    public ExecutionOutcome execute(
            String runId,
            Plan<C> plan,
            List<TraceEvent> trace,
            long startTime,
            Metrics startMetrics
    ) {
        Propeller<C> propeller = plan.propeller();
        C context = plan.context();
        Map<String, Object> params = propeller.buildToolParams(context);
        List<Tool<C>> tools = new ArrayList<>(propeller.pendingTools());
        tools.sort(Comparator.comparingInt(Tool<C>::priority).reversed());

        Metrics metrics = startMetrics;
        ToolExecutionMode executionMode = propeller.toolExecutionMode();
        int attempt = 0;
        float totalCost = 0.0F;
        boolean success = false;
        Object output = null;
        String error = "候选工具耗尽";
        boolean halt = false;

        while (!tools.isEmpty()
                && attempt <= properties.getToolMaxAttempts()
                && !halt) {
            Tool<C> tool = tools.get(0);
            emit(runId, trace, "TOOL_SELECTED", "选择工具 " + tool.name(), Map.of(
                    "propeller", propeller.name(),
                    "tool", tool.name(),
                    "attempt", attempt
            ));

            Map<String, Object> effectiveParams = new LinkedHashMap<>(params);
            ToolInteractionMode mode = tool.interactionMode();
            ToolResult result = null;

            if (mode == ToolInteractionMode.HUMAN_APPROVAL) {
                emit(runId, trace, ToolEventType.HUMAN_APPROVAL_REQUIRED.name(), "工具需要人工授权", Map.of(
                        "tool", tool.name()
                ));
                boolean approved = humanGateway != null
                        && humanGateway.approve(context, tool, effectiveParams);
                if (approved) {
                    emit(runId, trace, ToolEventType.HUMAN_APPROVED.name(), "人工授权通过", Map.of(
                            "tool", tool.name()
                    ));
                } else {
                    emit(runId, trace, ToolEventType.HUMAN_REJECTED.name(), "人工拒绝执行工具", Map.of(
                            "tool", tool.name()
                    ));
                    result = ToolResult.fail(tool.name(), "人工拒绝执行工具", 0.0F);
                }
            } else if (mode == ToolInteractionMode.HUMAN_INPUT) {
                emit(runId, trace, ToolEventType.HUMAN_INPUT_REQUIRED.name(), "工具需要人工输入", Map.of(
                        "tool", tool.name()
                ));
                if (humanGateway != null) {
                    Map<String, Object> input = humanGateway.requestInput(context, tool, effectiveParams);
                    if (input != null) {
                        effectiveParams.putAll(input);
                    }
                }
            }

            if (result == null) {
                emit(runId, trace, ToolEventType.TOOL_STARTED.name(), "工具开始执行", Map.of(
                        "tool", tool.name()
                ));
                try {
                    result = tool.execute(context, effectiveParams);
                } catch (Exception exception) {
                    String message = exception.getMessage() == null
                            ? exception.toString()
                            : exception.getMessage();
                    result = ToolResult.fail(tool.name(), message, 0.0F);
                }
            }

            applyStateUpdates(context, result, attempt);
            metrics = metrics.withCost(result.cost());
            totalCost += result.cost();

            ToolEvent event = result.success()
                    ? ToolEvent.of(ToolEventType.TOOL_SUCCEEDED, propeller.name(), tool.name(),
                    "工具执行成功", Map.of("attempt", attempt))
                    : ToolEvent.of(ToolEventType.TOOL_FAILED, propeller.name(), tool.name(),
                    result.error(), Map.of("attempt", attempt));
            emit(runId, trace, event.type().name(), event.detail(), Map.of("tool", tool.name()));

            ToolBlockerSnapshot<C> snapshot = new ToolBlockerSnapshot<>(
                    propeller,
                    List.copyOf(tools),
                    attempt,
                    metrics
            );
            ToolBlockerDecision decision = blockerChain.check(context, snapshot, event);
            if (decision.triggered()) {
                emit(runId, trace, "TOOL_BLOCKER", decision.reason(), Map.of(
                        "action", decision.action().name(),
                        "tool", tool.name()
                ));
                switch (decision.action()) {
                    case RETRY_TOOL -> attempt++;
                    case SKIP_TOOL, FALLBACK_TOOL -> {
                        tools.remove(0);
                        attempt = 0;
                    }
                    case HALT_TOOL -> halt = true;
                    case CONTINUE -> {
                        if (result.success()) {
                            success = true;
                            output = result.output();
                            if (executionMode == ToolExecutionMode.FIRST_SUCCESS) {
                                tools.clear();
                            } else {
                                tools.remove(0);
                                attempt = 0;
                            }
                        } else {
                            tools.remove(0);
                            attempt = 0;
                        }
                    }
                    default -> {
                    }
                }
            } else if (result.success()) {
                success = true;
                output = result.output();
                if (executionMode == ToolExecutionMode.FIRST_SUCCESS) {
                    tools.clear();
                } else {
                    tools.remove(0);
                    attempt = 0;
                }
            } else {
                tools.remove(0);
                attempt = 0;
            }
        }

        if (!success) {
            emit(runId, trace, ToolEventType.TOOL_EXHAUSTED.name(), error, Map.of("propeller", propeller.name()));
            ToolEvent exhausted = ToolEvent.of(
                    ToolEventType.TOOL_EXHAUSTED,
                    propeller.name(),
                    "none",
                    error,
                    Map.of("elapsedMs", System.currentTimeMillis() - startTime)
            );
            ToolBlockerSnapshot<C> snapshot = new ToolBlockerSnapshot<>(
                    propeller, List.of(), attempt, metrics
            );
            ToolBlockerDecision decision = blockerChain.check(context, snapshot, exhausted);
            if (decision.triggered()) {
                emit(runId, trace, "TOOL_BLOCKER", decision.reason(), Map.of(
                        "action", decision.action().name()
                ));
            }
        }

        StepResult stepResult = success
                ? StepResult.ok(output, Map.of(), totalCost)
                : StepResult.fail(error, totalCost);
        metrics = success
                ? metrics.withCompletion(propeller.progressWeight()).withDeviation(propeller.deviationCost())
                : metrics.withFailure();

        emit(runId, trace, ToolEventType.PROPELLER_COMPLETED.name(), "推进器执行结束", Map.of(
                "propeller", propeller.name(),
                "success", success,
                "completion", metrics.completion()
        ));
        plan.record(success ? "PROPELLER_OK" : "PROPELLER_FAILED", propeller.name(), metrics);

        return new ExecutionOutcome(stepResult, metrics);
    }

    private void emit(
            String runId,
            List<TraceEvent> trace,
            String type,
            String message,
            Map<String, Object> details
    ) {
        TraceSupport.emit(runId, trace, listeners, type, message, details);
    }

    @SuppressWarnings("unchecked")
    private void applyStateUpdates(C context, ToolResult result, int attempt) {
        if (!(context instanceof Map<?, ?> raw)) {
            return;
        }
        Map<String, Object> map = (Map<String, Object>) raw;
        Map<String, Object> updates = result.stateUpdates();
        if (!updates.isEmpty()) {
            map.putAll(updates);
        }

        ContextLedger contextLedger = ContextLedger.getOrCreate(map);
        contextLedger.recordExecution(
                "tool." + result.toolId() + "." + attempt,
                result.success() ? result.output() : result.error(),
                result.toolId(),
                result.success()
        );
        if (!result.success()) {
            return;
        }

        EvidenceLedger evidenceLedger = EvidenceLedger.getOrCreate(map);
        if (result.output() != null) {
            Evidence evidence = Evidence.tool(result.toolId(), result.output());
            evidenceLedger.add(evidence);
            contextLedger.recordResource(
                    "evidence." + evidence.id(),
                    evidence.content(),
                    evidence.source(),
                    evidence.confidence(),
                    List.of(evidence.id())
            );
        }
        for (Map.Entry<String, Object> entry : updates.entrySet()) {
            Evidence evidence = Evidence.state(result.toolId(), entry.getKey(), entry.getValue());
            evidenceLedger.add(evidence);
            contextLedger.recordResource(
                    "evidence." + evidence.id(),
                    evidence.content(),
                    evidence.source(),
                    evidence.confidence(),
                    List.of(evidence.id())
            );
        }
    }

    public record ExecutionOutcome(StepResult stepResult, Metrics metrics) {
    }
}
