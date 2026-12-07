package io.github.loom.planner.core.engine;

import io.github.loom.graph.api.CheckpointStore;
import io.github.loom.graph.store.InMemoryCheckpointStore;
import io.github.loom.planner.core.blocker.PlanConfidenceGuard;
import io.github.loom.planner.core.blocker.PlanErrorLimitBlocker;
import io.github.loom.planner.core.blocker.PlanResourceGuard;
import io.github.loom.planner.core.blocker.ToolFallbackBlocker;
import io.github.loom.planner.core.blocker.ToolHaltBlocker;
import io.github.loom.planner.core.blocker.ToolRetryBlocker;
import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.core.support.DefaultPlanBlockerChain;
import io.github.loom.planner.core.support.DefaultToolBlockerChain;
import io.github.loom.planner.core.support.DefaultToolRegistry;
import io.github.loom.planner.core.support.NoOpHumanInteractionGateway;
import io.github.loom.planner.core.support.PropellerBuilderRegistry;
import io.github.loom.planner.core.support.PropellerFactory;
import io.github.loom.planner.sdk.api.Planner;
import io.github.loom.planner.sdk.api.Propeller;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.decision.PlanDecision;
import io.github.loom.planner.sdk.model.Metrics;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanComposition;
import io.github.loom.planner.sdk.model.PlanInitPolicy;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.RunResult;
import io.github.loom.planner.sdk.model.StepResult;
import io.github.loom.planner.sdk.model.ToolResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompositeExecutionModeTest {

    @Test
    void shouldExecuteSubPlansInParallelWhenScheduleIsParallel() {
        AtomicInteger first = new AtomicInteger();
        AtomicInteger second = new AtomicInteger();
        LoomProperties properties = new LoomProperties();
        CompositePlanner planner = new CompositePlanner(
                List.of(tool("parallel-tool-1", true, first), tool("parallel-tool-2", true, second)),
                Plan.SubPlansMode.PARALLEL_INDEPENDENT
        );

        RunResult<?> result = engine(planner, properties).execute(
                PlanRequest.of("并行子计划", Map.of(), 0, 3),
                Map.of()
        );

        assertEquals("SUCCESS", result.terminalReason());
        assertEquals(2, finishedEvents(result));
        assertTrue(first.get() >= 1);
        assertEquals(1, second.get());
    }

    @Test
    void shouldCancelRemainingWhenStrictSequenceFails() {
        AtomicInteger first = new AtomicInteger();
        AtomicInteger second = new AtomicInteger();
        LoomProperties properties = new LoomProperties();
        properties.setToolMaxAttempts(1);
        CompositePlanner planner = new CompositePlanner(
                List.of(tool("strict-fail", false, first), tool("strict-success", true, second)),
                Plan.SubPlansMode.STRICT_SEQUENCE
        );

        RunResult<?> result = engine(planner, properties).execute(
                PlanRequest.of("严格串行", Map.of(), 0, 3),
                Map.of()
        );

        assertEquals("SUBPLAN_FAILED", result.terminalReason());
        assertEquals(1, finishedEvents(result));
        assertTrue(first.get() >= 1);
        assertEquals(0, second.get());
    }

    @Test
    void shouldContinueRemainingWhenSerialIndependentFails() {
        AtomicInteger first = new AtomicInteger();
        AtomicInteger second = new AtomicInteger();
        LoomProperties properties = new LoomProperties();
        properties.setToolMaxAttempts(1);
        CompositePlanner planner = new CompositePlanner(
                List.of(tool("serial-fail", false, first), tool("serial-success", true, second)),
                Plan.SubPlansMode.SERIAL_INDEPENDENT
        );

        RunResult<?> result = engine(planner, properties).execute(
                PlanRequest.of("独立串行", Map.of(), 0, 3),
                Map.of()
        );

        assertEquals("SUBPLAN_FAILED", result.terminalReason());
        assertEquals(2, finishedEvents(result));
        assertTrue(first.get() >= 1);
        assertEquals(1, second.get());
    }

    @Test
    void shouldReturnDegradedWhenBestEffortHasOneSuccess() {
        AtomicInteger first = new AtomicInteger();
        AtomicInteger second = new AtomicInteger();
        LoomProperties properties = new LoomProperties();
        properties.setToolMaxAttempts(1);
        CompositePlanner planner = new CompositePlanner(
                List.of(tool("best-fail", false, first), tool("best-success", true, second)),
                Plan.SubPlansMode.of(
                        Plan.SubPlansMode.Dependency.INDEPENDENT,
                        Plan.SubPlansMode.Schedule.SEQUENTIAL,
                        Plan.SubPlansMode.FailurePolicy.BEST_EFFORT
                )
        );

        RunResult<?> result = engine(planner, properties).execute(
                PlanRequest.of("最佳努力", Map.of(), 0, 3),
                Map.of()
        );

        assertEquals("DEGRADED", result.terminalReason());
        assertEquals(2, finishedEvents(result));
        assertTrue(first.get() >= 1);
        assertEquals(1, second.get());
    }

    private DefaultLoomEngine engine(Planner<Map<String, Object>> planner, LoomProperties properties) {
        PropellerFactory<Map<String, Object>> factory =
                new PropellerFactory<>(new PropellerBuilderRegistry<>(), new DefaultToolRegistry<>());
        CheckpointStore<String, EngineCheckpoint> checkpointStore = new InMemoryCheckpointStore<>();
        return new DefaultLoomEngine(
                planner,
                factory,
                new DefaultPlanBlockerChain<>(List.of(
                        new PlanResourceGuard<>(properties.getMaxCost()),
                        new PlanConfidenceGuard<>(properties.getMinCandidateConfidence()),
                        new PlanErrorLimitBlocker<>(properties.getMaxFailureCount())
                )),
                new DefaultToolBlockerChain<>(List.of(
                        new ToolRetryBlocker<>(properties.getToolMaxAttempts()),
                        new ToolFallbackBlocker<>(),
                        new ToolHaltBlocker<>()
                )),
                new NoOpHumanInteractionGateway<>(),
                checkpointStore,
                properties,
                List.of()
        );
    }

    private long finishedEvents(RunResult<?> result) {
        return result.trace().stream()
                .filter(event -> "SUBPLAN_FINISHED".equals(event.type()))
                .count();
    }

    private Tool<Map<String, Object>> tool(String name, boolean success, AtomicInteger executions) {
        return new Tool<>() {
            @Override public String name() { return name; }
            @Override public Set<String> tags() { return Set.of("initial"); }
            @Override public int priority() { return 0; }
            @Override public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
                executions.incrementAndGet();
                return success
                        ? ToolResult.ok(name, "ok", Map.of(), 0.0F)
                        : ToolResult.fail(name, "failed", 0.0F);
            }
        };
    }

    private static final class CompositePlanner implements Planner<Map<String, Object>> {

        private final List<Tool<Map<String, Object>>> tools;
        private final Plan.SubPlansMode mode;

        private CompositePlanner(List<Tool<Map<String, Object>>> tools, Plan.SubPlansMode mode) {
            this.tools = tools;
            this.mode = mode;
        }

        @Override
        public Plan<Map<String, Object>> plan(PlanRequest request, Map<String, Object> context) {
            List<Plan<Map<String, Object>>> children = List.of(
                    determined("子计划1", request, context, tools.get(0), "propeller-1"),
                    determined("子计划2", request, context, tools.get(1), "propeller-2")
            );
            Plan<Map<String, Object>> root = Plan.composite(
                    "复合根计划",
                    request,
                    this,
                    context,
                    null,
                    PlanInitPolicy.none(),
                    PlanComposition.SEQUENCE,
                    children
            );
            root.setSubPlansMode(mode);
            return root;
        }

        private Plan<Map<String, Object>> determined(
                String name,
                PlanRequest request,
                Map<String, Object> context,
                Tool<Map<String, Object>> tool,
                String propellerName
        ) {
            return Plan.determined(
                    name,
                    request,
                    this,
                    context,
                    propeller(propellerName, tool),
                    null,
                    PlanInitPolicy.none()
            );
        }

        private Propeller<Map<String, Object>> propeller(
                String name,
                Tool<Map<String, Object>> tool
        ) {
            return new Propeller<>() {
                @Override public String name() { return name; }
                @Override public String goal() { return name; }
                @Override public Set<String> tags() { return Set.of("initial"); }
                @Override public List<Tool<Map<String, Object>>> pendingTools() { return List.of(tool); }
                @Override public float progressWeight() { return 1.0F; }
                @Override public int priority() { return 0; }
            };
        }

        @Override
        public List<Plan<Map<String, Object>>> expand(Plan<Map<String, Object>> plan, int count) {
            return List.of();
        }

        @Override
        public PlanDecision<Map<String, Object>> decide(
                Plan<Map<String, Object>> plan,
                StepResult lastResult,
                Map<String, Object> context,
                Metrics metrics
        ) {
            return PlanDecision.none();
        }
    }
}
