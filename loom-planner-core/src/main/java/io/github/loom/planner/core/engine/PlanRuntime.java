package io.github.loom.planner.core.engine;

import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.core.support.PropellerFactory;
import io.github.loom.planner.sdk.api.Planner;
import io.github.loom.planner.sdk.api.PlanBlockerChain;
import io.github.loom.planner.sdk.api.TraceListener;
import io.github.loom.planner.sdk.decision.PlanBlockerDecision;
import io.github.loom.planner.sdk.decision.PlanBlockerSnapshot;
import io.github.loom.planner.sdk.decision.PlanDecision;
import io.github.loom.planner.sdk.model.Metrics;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanResult;
import io.github.loom.planner.sdk.model.PropellerBuildResult;
import io.github.loom.planner.sdk.model.StepResult;
import io.github.loom.planner.sdk.model.TraceEvent;
import io.github.loom.planner.sdk.model.context.ContextLedger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class PlanRuntime<C> {

    private final Planner<C> planner;
    private final PropellerFactory<C> propellerFactory;
    private final PlanBlockerChain<C> blockerChain;
    private final ExecutionRuntime<C> executionRuntime;
    private final LoomProperties properties;
    private final List<TraceListener> listeners;

    public PlanRuntime(
            Planner<C> planner,
            PropellerFactory<C> propellerFactory,
            PlanBlockerChain<C> blockerChain,
            ExecutionRuntime<C> executionRuntime,
            LoomProperties properties,
            List<TraceListener> listeners
    ) {
        this.planner = planner;
        this.propellerFactory = propellerFactory;
        this.blockerChain = blockerChain;
        this.executionRuntime = executionRuntime;
        this.properties = properties;
        this.listeners = listeners == null ? List.of() : List.copyOf(listeners);
    }

    public PlanResult<C> execute(
            String runId,
            Plan<C> startPlan,
            List<TraceEvent> trace,
            long startTime,
            int replanCount
    ) {
        return execute(runId, startPlan, trace, startTime, replanCount, 0);
    }

    private PlanResult<C> execute(
            String runId,
            Plan<C> startPlan,
            List<TraceEvent> trace,
            long startTime,
            int replanCount,
            int buildAttempts
    ) {
        Plan<C> plan = startPlan;
        plan.setStatus(io.github.loom.planner.sdk.model.PlanStatus.RUNNING);
        Metrics metrics = plan.metrics();

        if (plan.hasSubPlans()) {
            return executeComposite(runId, plan, trace, startTime, replanCount, buildAttempts);
        }

        if (plan.isDetermined()) {
            ExecutionRuntime.ExecutionOutcome outcome =
                    executionRuntime.execute(runId, plan, trace, startTime, metrics);
            metrics = outcome.metrics();
            boolean success = outcome.stepResult().success();

            if (!success && buildAttempts < properties.getMaxBuildAttempts()) {
                setFailureContext(plan.context(), outcome.stepResult().error());
                PropellerBuildResult<C> rebuild = propellerFactory.generateByPlan(plan);
                if (rebuild.buildable() && rebuild.propeller() != null) {
                    plan.determineByIntent(rebuild.propeller());
                    plan.record("PROPELLER_REBUILD", rebuild.source(), metrics);
                    emit(runId, trace, "PROPELLER_REBUILT", "工具失败后重新构建推进器", Map.of(
                            "source", rebuild.source(),
                            "attempt", buildAttempts + 1
                    ));
                    return execute(runId, plan, trace, startTime, replanCount, buildAttempts + 1);
                }
            }

            String reason = success
                    ? (metrics.complete() ? "SUCCESS" : "DETERMINED_DONE")
                    : "PROPELLER_FAILED";
            return finish(plan, success, reason, metrics, outcome.stepResult().output(), outcome.stepResult());
        }

        boolean templateExpanded = false;
        if (plan.needsCandidatePlans()) {
            int expandCount = Math.max(1, Math.max(properties.getTopK(), plan.initPolicy().count()));
            List<Plan<C>> expanded = planner.expand(plan, expandCount);
            templateExpanded = hasTemplateMark(plan);
            for (Plan<C> child : expanded) {
                if (child == null || child == plan) {
                    continue;
                }
                child.setParentPlan(plan);
                plan.addPendingPlan(child);
            }
        }

        PropellerBuildResult<C> build = templateExpanded
                ? PropellerBuildResult.notBuildable("模板已展开，跳过常规构建")
                : propellerFactory.generateByPlan(plan);
        if (build.buildable() && build.propeller() != null) {
            plan.determineByIntent(build.propeller());
            plan.record("PLAN_DETERMINED", build.source(), metrics);
            emit(runId, trace, "PLAN_DETERMINED", "计划已构建为推进器", Map.of(
                    "source", build.source(),
                    "planId", plan.id()
            ));
            return execute(runId, plan, trace, startTime, replanCount, buildAttempts);
        }

        if (plan.pendingPlans().isEmpty()) {
            plan.initializePendingPlans(1, Math.max(1, plan.initPolicy().count()));
        }
        if (plan.pendingPlans().isEmpty()) {
            return finish(plan, false, "UNBUILDABLE_PLAN", metrics, null,
                    StepResult.fail(build.reason(), 0.0F));
        }

        int localReplanCount = replanCount;
        int maxLoops = properties.getMaxDepth() * Math.max(1, properties.getTopK()) * 4;
        Object lastOutput = null;
        StepResult lastStepResult = StepResult.ok(null, Map.of(), 0.0F);
        String terminalReason = null;

        while (plan.hasCurrentPlan() && localReplanCount <= properties.getMaxDepth()) {
            metrics = metrics.nextLoop();
            if (metrics.loopCount() > maxLoops) {
                terminalReason = "MAX_STEPS";
                break;
            }

            PlanBlockerSnapshot<C> snapshot = new PlanBlockerSnapshot<>(
                    plan,
                    plan.pendingPlans(),
                    metrics,
                    System.currentTimeMillis() - startTime
            );
            PlanBlockerDecision blockerDecision = blockerChain.check(plan.context(), snapshot);
            if (blockerDecision.triggered()) {
                emit(runId, trace, "PLAN_BLOCKER", blockerDecision.reason(), Map.of(
                        "action", blockerDecision.action().name(),
                        "planId", plan.id()
                ));
                switch (blockerDecision.action()) {
                    case HALT_SYSTEM -> {
                        plan.setStatus(io.github.loom.planner.sdk.model.PlanStatus.HALTED);
                        return finish(plan, false, "HALT_SYSTEM", metrics, lastOutput, lastStepResult);
                    }
                    case STOP_PLAN -> {
                        plan.record("STOP_PLAN", blockerDecision.reason(), metrics);
                        plan.advance();
                        continue;
                    }
                    case RESET_PLAN -> {
                        Plan<C> reset = planner.plan(plan.request(), plan.context());
                        plan.adopt(reset);
                        plan.initializePendingPlans(
                                properties.getPendingPlanInitDepth(),
                                properties.getPendingPlanInitCount()
                        );
                        localReplanCount++;
                        continue;
                    }
                    case SWITCH_PLAN -> {
                        Plan<C> target = plan.resolvePlanById(blockerDecision.targetPlanId());
                        if (target != null && target != plan) {
                            if (plan.selectPendingPlan(target.id())) {
                                continue;
                            }
                            return execute(runId, target, trace, startTime, localReplanCount, buildAttempts);
                        }
                    }
                    case ROLLBACK -> {
                        Plan<C> target = plan.rollbackToAnchor(blockerDecision.anchorId());
                        if (target != null && target != plan) {
                            return execute(runId, target, trace, startTime, localReplanCount, buildAttempts);
                        }
                    }
                    case COMPLETE_WITH_DEVIATION -> {
                        metrics = metrics.withCompletion(1.0F).withDeviation(blockerDecision.deviationPenalty());
                        plan.record("FORCE_COMPLETE", blockerDecision.reason(), metrics);
                        plan.advance();
                        continue;
                    }
                    case CONTINUE -> {
                    }
                    default -> {
                    }
                }
            }

            Plan<C> child = plan.currentPendingPlan();
            PlanResult<C> childResult = execute(runId, child, trace, startTime, localReplanCount, buildAttempts);
            metrics = merge(metrics, childResult.metrics());
            lastOutput = childResult.output();
            lastStepResult = childResult.stepResult();
            plan.record("CHILD_FINISHED", child.name() + " -> " + childResult.terminalReason(), metrics);
            addRecentOutput(plan.context(), lastOutput);

            PlanDecision<C> decision =
                    planner.decide(plan, lastStepResult, plan.context(), metrics);
            emit(runId, trace, "PLAN_DECISION", decision.reason(), Map.of(
                    "action", decision.action().name(),
                    "planId", plan.id()
            ));

            switch (decision.action()) {
                case EXPAND -> {
                    for (Plan<C> added : decision.expandPlans()) {
                        added.setParentPlan(plan);
                        plan.addPendingPlan(added);
                    }
                }
                case SWITCH_PLAN -> {
                    Plan<C> target = plan.resolvePlanById(decision.targetPlanId());
                    if (target != null && target != plan) {
                        if (plan.selectPendingPlan(target.id())) {
                            continue;
                        }
                        return execute(runId, target, trace, startTime, localReplanCount, buildAttempts);
                    }
                }
                case ROLLBACK -> {
                    Plan<C> target = plan.rollbackToAnchor(decision.anchorId());
                    if (target != null && target != plan) {
                        return execute(runId, target, trace, startTime, localReplanCount, buildAttempts);
                    }
                }
                case RESET_PLAN -> {
                    Plan<C> reset = planner.plan(plan.request(), plan.context());
                    plan.adopt(reset);
                    plan.initializePendingPlans(
                            properties.getPendingPlanInitDepth(),
                            properties.getPendingPlanInitCount()
                    );
                    localReplanCount++;
                }
                case STOP_PLAN -> plan.advance();
                case NONE -> plan.advance();
                default -> plan.advance();
            }
        }

        if (terminalReason == null) {
            if (metrics.complete()) {
                terminalReason = metrics.deviation() > properties.getDeviationTolerance()
                        ? "DEGRADED"
                        : "SUCCESS";
            } else {
                terminalReason = "PLAN_EXHAUSTED";
            }
        }
        boolean success = "SUCCESS".equals(terminalReason) || "DEGRADED".equals(terminalReason);
        return finish(plan, success, terminalReason, metrics, lastOutput, lastStepResult);
    }

    private PlanResult<C> executeComposite(
            String runId,
            Plan<C> plan,
            List<TraceEvent> trace,
            long startTime,
            int replanCount,
            int buildAttempts
    ) {
        Plan.SubPlansMode mode = plan.subPlansMode();
        if (mode.isParallel()) {
            return executeCompositeParallel(runId, plan, trace, startTime, replanCount, buildAttempts);
        }
        Metrics aggregate = Metrics.empty();
        Object lastOutput = null;
        StepResult lastStepResult = StepResult.ok(null, Map.of(), 0.0F);
        boolean allSuccess = true;
        boolean anySuccess = false;

        for (Plan<C> child : plan.subPlans()) {
            PlanResult<C> childResult =
                    execute(runId, child, trace, startTime, replanCount, buildAttempts);
            aggregate = merge(aggregate, childResult.metrics());
            plan.setMetrics(aggregate);
            if (childResult.output() != null) {
                lastOutput = childResult.output();
            }
            lastStepResult = childResult.stepResult();
            plan.advanceSubPlan();
            plan.record("SUBPLAN_FINISHED", child.name() + " -> " + childResult.terminalReason(), aggregate);
            emit(runId, trace, "SUBPLAN_FINISHED", child.name(), Map.of(
                    "planId", plan.id(),
                    "childPlanId", child.id(),
                    "success", childResult.success(),
                    "dependency", mode.dependency().name(),
                    "schedule", mode.schedule().name(),
                    "failurePolicy", mode.failurePolicy().name()
            ));
            allSuccess = allSuccess && childResult.success();
            anySuccess = anySuccess || childResult.success();
            if (!childResult.success() && mode.cancelRestOnFailure()) {
                return finish(plan, false, "SUBPLAN_FAILED", aggregate, lastOutput, lastStepResult);
            }
        }

        return finishComposite(plan, aggregate, lastOutput, lastStepResult, allSuccess, anySuccess);
    }

    private PlanResult<C> executeCompositeParallel(
            String runId,
            Plan<C> plan,
            List<TraceEvent> trace,
            long startTime,
            int replanCount,
            int buildAttempts
    ) {
        Plan.SubPlansMode mode = plan.subPlansMode();
        List<Plan<C>> children = plan.subPlans();
        if (children.isEmpty()) {
            return finish(plan, true, "SUCCESS", Metrics.empty(), null,
                    StepResult.ok(null, Map.of(), 0.0F));
        }

        ExecutorService executor = Executors.newFixedThreadPool(Math.min(children.size(), 4));
        List<Future<PlanResult<C>>> futures = new ArrayList<>();
        for (Plan<C> child : children) {
            futures.add(executor.submit(
                    () -> execute(runId, child, trace, startTime, replanCount, buildAttempts)
            ));
        }

        Metrics aggregate = Metrics.empty();
        Object lastOutput = null;
        StepResult lastStepResult = StepResult.ok(null, Map.of(), 0.0F);
        boolean allSuccess = true;
        boolean anySuccess = false;
        try {
            for (int i = 0; i < futures.size(); i++) {
                Plan<C> child = children.get(i);
                PlanResult<C> childResult = futures.get(i).get();
                aggregate = merge(aggregate, childResult.metrics());
                plan.setMetrics(aggregate);
                if (childResult.output() != null) {
                    lastOutput = childResult.output();
                }
                lastStepResult = childResult.stepResult();
                plan.advanceSubPlan();
                plan.record("SUBPLAN_FINISHED", child.name() + " -> " + childResult.terminalReason(), aggregate);
                emit(runId, trace, "SUBPLAN_FINISHED", child.name(), Map.of(
                        "planId", plan.id(),
                        "childPlanId", child.id(),
                        "success", childResult.success(),
                        "mode", "PARALLEL",
                        "dependency", mode.dependency().name(),
                        "schedule", mode.schedule().name(),
                        "failurePolicy", mode.failurePolicy().name()
                ));
                allSuccess = allSuccess && childResult.success();
                anySuccess = anySuccess || childResult.success();
                if (!childResult.success() && mode.cancelRestOnFailure()) {
                    int cancelled = cancelRemaining(futures, i + 1);
                    if (cancelled > 0) {
                        emit(runId, trace, "SUBPLAN_CANCELLED", "取消剩余并行子计划 " + cancelled + " 个", Map.of(
                                "planId", plan.id(),
                                "cancelled", cancelled,
                                "failurePolicy", mode.failurePolicy().name()
                        ));
                    }
                    break;
                }
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            lastStepResult = StepResult.fail("并行子计划执行被中断: " + exception.getMessage(), 0.0F);
            allSuccess = false;
        } catch (ExecutionException exception) {
            lastStepResult = StepResult.fail("并行子计划执行失败: " + exception.getMessage(), 0.0F);
            allSuccess = false;
        } finally {
            executor.shutdownNow();
        }

        return finishComposite(plan, aggregate, lastOutput, lastStepResult, allSuccess, anySuccess);
    }

    private int cancelRemaining(List<Future<PlanResult<C>>> futures, int fromIndex) {
        int cancelled = 0;
        for (int i = fromIndex; i < futures.size(); i++) {
            if (futures.get(i).cancel(true)) {
                cancelled++;
            }
        }
        return cancelled;
    }

    private PlanResult<C> finishComposite(
            Plan<C> plan,
            Metrics aggregate,
            Object lastOutput,
            StepResult lastStepResult,
            boolean allSuccess,
            boolean anySuccess
    ) {
        boolean success = switch (plan.subPlansMode().failurePolicy()) {
            case CANCEL_REST, CONTINUE_ALL -> allSuccess;
            case BEST_EFFORT -> anySuccess;
        };
        String reason = success && !allSuccess ? "DEGRADED" : success ? "SUCCESS" : "SUBPLAN_FAILED";
        return finish(plan, success, reason, aggregate, lastOutput, lastStepResult);
    }

    private Metrics merge(Metrics left, Metrics right) {
        return new Metrics(
                Math.max(left.completion(), right.completion()),
                left.deviation() + right.deviation(),
                left.totalCost() + right.totalCost(),
                left.failureCount() + right.failureCount(),
                left.loopCount() + right.loopCount()
        );
    }

    @SuppressWarnings("unchecked")
    private boolean hasTemplateMark(Plan<C> plan) {
        if (!(plan.context() instanceof Map<?, ?> map)) {
            return false;
        }
        return ContextLedger.getOrCreate((Map<String, Object>) map)
                .isFlag(plan.id(), "templateExpanded");
    }

    @SuppressWarnings("unchecked")
    private void setFailureContext(C context, String error) {
        if (!(context instanceof Map<?, ?> raw)) {
            return;
        }
        ContextLedger.getOrCreate((Map<String, Object>) raw)
                .addFailure(error == null ? "unknown tool failure" : error);
    }

    private PlanResult<C> finish(
            Plan<C> plan,
            boolean success,
            String terminalReason,
            Metrics metrics,
            Object output,
            StepResult stepResult
    ) {
        plan.setMetrics(metrics);
        if (plan.status() != io.github.loom.planner.sdk.model.PlanStatus.HALTED) {
            plan.setStatus(success
                    ? io.github.loom.planner.sdk.model.PlanStatus.COMPLETED
                    : io.github.loom.planner.sdk.model.PlanStatus.FAILED);
        }
        PlanResult<C> result = PlanResult.of(success, terminalReason, metrics, output, plan, stepResult);
        plan.setResult(result);
        plan.record("PLAN_FINISHED", terminalReason, metrics);
        return result;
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
    private void addRecentOutput(C context, Object output) {
        if (!(context instanceof Map<?, ?> raw) || output == null) {
            return;
        }
        ContextLedger.getOrCreate((Map<String, Object>) raw).addRecentOutput(output);
    }
}
