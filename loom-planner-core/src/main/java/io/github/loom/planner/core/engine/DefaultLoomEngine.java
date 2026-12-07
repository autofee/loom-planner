package io.github.loom.planner.core.engine;

import io.github.loom.graph.api.CheckpointStore;
import io.github.loom.graph.model.Checkpoint;
import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.core.report.ReportValidator;
import io.github.loom.planner.core.support.PropellerFactory;
import io.github.loom.planner.sdk.api.HumanInteractionGateway;
import io.github.loom.planner.sdk.api.LoomEngine;
import io.github.loom.planner.sdk.api.PlanBlockerChain;
import io.github.loom.planner.sdk.api.Planner;
import io.github.loom.planner.sdk.api.ToolBlockerChain;
import io.github.loom.planner.sdk.api.TraceListener;
import io.github.loom.planner.sdk.exception.LoomException;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.PlanResult;
import io.github.loom.planner.sdk.model.RunResult;
import io.github.loom.planner.sdk.model.TraceEvent;
import io.github.loom.planner.sdk.model.context.ContextLedger;
import io.github.loom.planner.sdk.model.intent.IntentSet;
import io.github.loom.planner.sdk.model.report.EvidenceLedger;
import io.github.loom.planner.sdk.model.report.ReportContract;
import io.github.loom.planner.sdk.model.report.ReportValidation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class DefaultLoomEngine implements LoomEngine<Map<String, Object>> {

    private final Planner<Map<String, Object>> planner;
    private final CheckpointStore<String, EngineCheckpoint> checkpointStore;
    private final LoomProperties properties;
    private final List<TraceListener> listeners;
    private final PlanRuntime<Map<String, Object>> planRuntime;
    private final ReportValidator reportValidator;
    private final Map<String, Plan<Map<String, Object>>> activePlans = new ConcurrentHashMap<>();

    public DefaultLoomEngine(
            Planner<Map<String, Object>> planner,
            PropellerFactory<Map<String, Object>> propellerFactory,
            PlanBlockerChain<Map<String, Object>> planBlockerChain,
            ToolBlockerChain<Map<String, Object>> toolBlockerChain,
            HumanInteractionGateway<Map<String, Object>> humanGateway,
            CheckpointStore<String, EngineCheckpoint> checkpointStore,
            LoomProperties properties,
            List<TraceListener> listeners
    ) {
        this(
                planner,
                propellerFactory,
                planBlockerChain,
                toolBlockerChain,
                humanGateway,
                checkpointStore,
                properties,
                listeners,
                new ReportValidator()
        );
    }

    public DefaultLoomEngine(
            Planner<Map<String, Object>> planner,
            PropellerFactory<Map<String, Object>> propellerFactory,
            PlanBlockerChain<Map<String, Object>> planBlockerChain,
            ToolBlockerChain<Map<String, Object>> toolBlockerChain,
            HumanInteractionGateway<Map<String, Object>> humanGateway,
            CheckpointStore<String, EngineCheckpoint> checkpointStore,
            LoomProperties properties,
            List<TraceListener> listeners,
            ReportValidator reportValidator
    ) {
        this.planner = planner;
        this.checkpointStore = checkpointStore;
        this.properties = properties;
        this.listeners = listeners == null ? List.of() : List.copyOf(listeners);
        this.reportValidator = reportValidator == null ? new ReportValidator() : reportValidator;
        ExecutionRuntime<Map<String, Object>> executionRuntime =
                new ExecutionRuntime<>(toolBlockerChain, humanGateway, properties, this.listeners);
        this.planRuntime = new PlanRuntime<>(
                planner, propellerFactory, planBlockerChain, executionRuntime, properties, this.listeners
        );
    }

    @Override
    public RunResult execute(PlanRequest request, Map<String, Object> context) {
        String runId = UUID.randomUUID().toString();
        Map<String, Object> workingContext =
                context == null ? new LinkedHashMap<>() : new LinkedHashMap<>(context);
        workingContext.put("loom.depth", request.depth());

        ContextLedger contextLedger = ContextLedger.getOrCreate(workingContext);
        contextLedger.recordInteraction("user.goal", request.masterGoal(), "PlanRequest");
        contextLedger.recordInteraction("user.inputs", request.inputs(), "PlanRequest");
        ReportContract contract = reportContract(workingContext);
        contextLedger.recordIntent(
                "report.contract",
                contract,
                reportContractSource(workingContext)
        );

        Plan<Map<String, Object>> root = planner.plan(request, workingContext);
        root.initializePendingPlans(
                properties.getPendingPlanInitDepth(),
                properties.getPendingPlanInitCount()
        );
        contextLedger.recordPlanning(
                "root.plan." + root.id(),
                root.name() + " -> " + root.pendingPlans().stream().map(Plan::name).toList(),
                planner.getClass().getSimpleName()
        );
        activePlans.put(runId, root);

        List<TraceEvent> trace = Collections.synchronizedList(new ArrayList<>());
        emit(runId, trace, "PLAN_CREATED", "生成根计划 " + root.id(), Map.of(
                "goal", root.name(),
                "pendingPlans", root.pendingPlans().size()
        ));

        PlanResult<Map<String, Object>> result =
                planRuntime.execute(runId, root, trace, System.currentTimeMillis(), 0);
        activePlans.put(runId, result.plan());
        emitFinished(runId, trace, result);
        saveCheckpoint(runId, result.plan(), workingContext, 0);
        return toRunResult(runId, result, trace, workingContext);
    }

    @Override
    public RunResult resume(String runId, Map<String, Object> context) {
        EngineCheckpoint checkpoint = loadCheckpoint(runId);
        Plan<Map<String, Object>> plan = checkpoint.plan();
        Map<String, Object> workingContext = new LinkedHashMap<>(checkpoint.context());
        if (context != null) {
            workingContext.putAll(context);
        }
        activePlans.put(runId, plan);

        List<TraceEvent> trace = Collections.synchronizedList(new ArrayList<>());
        emit(runId, trace, "RESUMED", "从检查点恢复计划 " + plan.id(), Map.of("runId", runId));
        PlanResult<Map<String, Object>> result = planRuntime.execute(
                runId, plan, trace, System.currentTimeMillis(), checkpoint.replanCount()
        );
        activePlans.put(runId, result.plan());
        emitFinished(runId, trace, result);
        saveCheckpoint(runId, result.plan(), workingContext, checkpoint.replanCount());
        return toRunResult(runId, result, trace, workingContext);
    }

    @Override
    public void markAnchor(String runId, String anchorId) {
        Plan<Map<String, Object>> plan = activePlans.get(runId);
        if (plan == null) {
            throw new LoomException("No active plan for run: " + runId);
        }
        plan.markAnchor(anchorId);
    }

    @Override
    public RunResult rollbackToAnchor(String runId, String anchorId) {
        Plan<Map<String, Object>> current = activePlans.get(runId);
        if (current == null) {
            throw new LoomException("No active plan for run: " + runId);
        }
        Plan<Map<String, Object>> target = planner.rollbackToAnchor(current, anchorId);
        if (target == null) {
            throw new LoomException("Anchor not found: " + anchorId);
        }
        activePlans.put(runId, target);

        List<TraceEvent> trace = Collections.synchronizedList(new ArrayList<>());
        emit(runId, trace, "ANCHOR_ROLLBACK", "回退到埋点 " + anchorId, Map.of(
                "planId", target.id(),
                "depth", target.depth()
        ));
        PlanResult<Map<String, Object>> result =
                planRuntime.execute(runId, target, trace, System.currentTimeMillis(), 0);
        activePlans.put(runId, result.plan());
        emitFinished(runId, trace, result);
        saveCheckpoint(runId, result.plan(), target.context(), 0);
        return toRunResult(runId, result, trace, target.context());
    }

    private EngineCheckpoint loadCheckpoint(String runId) {
        if (checkpointStore == null) {
            throw new LoomException("Checkpoint store is not configured");
        }
        Checkpoint<EngineCheckpoint> loaded = checkpointStore.load(runId);
        if (loaded == null || loaded.state() == null) {
            throw new LoomException("Checkpoint not found: " + runId);
        }
        return loaded.state();
    }

    private void saveCheckpoint(
            String runId,
            Plan<Map<String, Object>> plan,
            Map<String, Object> context,
            int replanCount
    ) {
        if (checkpointStore == null || !properties.isCheckpointEnabled()) {
            return;
        }
        checkpointStore.save(
                runId,
                "plan-" + plan.id(),
                new EngineCheckpoint(runId, plan, new LinkedHashMap<>(context), replanCount)
        );
    }

    private void emitFinished(String runId, List<TraceEvent> trace, PlanResult<?> result) {
        emit(runId, trace, "RUN_FINISHED", result.terminalReason(), Map.of(
                "completion", result.metrics().completion(),
                "deviation", result.metrics().deviation(),
                "cost", result.metrics().totalCost()
        ));
    }

    private RunResult toRunResult(
            String runId,
            PlanResult<Map<String, Object>> result,
            List<TraceEvent> trace,
            Map<String, Object> context
    ) {
        EvidenceLedger ledger = EvidenceLedger.from(context);
        ReportContract contract = reportContract(context);
        ReportValidation validation = reportValidator.validate(
                result.output(),
                contract,
                ledger,
                ContextLedger.from(context)
        );
        emit(runId, trace, "REPORT_VALIDATED", validation.passed() ? "报告检验通过" : "报告检验未通过", Map.of(
                "passed", validation.passed(),
                "score", validation.score(),
                "supportRatio", validation.supportRatio(),
                "coverage", validation.coverage(),
                "consistency", validation.consistency(),
                "evidenceCount", validation.evidenceCount()
        ));
        Object rawIntents = context == null ? null : context.get(IntentSet.CONTEXT_KEY);
        IntentSet intents = rawIntents instanceof IntentSet set ? set : IntentSet.empty();
        return new RunResult<>(
                runId,
                result.metrics(),
                result.terminalReason(),
                result.output(),
                trace,
                result.plan(),
                validation,
                ContextLedger.from(context).all(),
                intents
        );
    }

    private ReportContract reportContract(Map<String, Object> context) {
        Object raw = context == null ? null : context.get(ReportContract.CONTEXT_KEY);
        return raw instanceof ReportContract contract ? contract : ReportContract.defaults();
    }

    private String reportContractSource(Map<String, Object> context) {
        Object raw = context == null ? null : context.get(ReportContract.CONTEXT_KEY);
        return raw instanceof ReportContract ? "context" : "default";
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
}
