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
import io.github.loom.planner.core.planner.RuleBasedPlanner;
import io.github.loom.planner.core.support.ConfidenceScorer;
import io.github.loom.planner.core.support.DefaultPlanBlockerChain;
import io.github.loom.planner.core.support.DefaultToolBlockerChain;
import io.github.loom.planner.core.support.NoOpHumanInteractionGateway;
import io.github.loom.planner.core.support.PropellerBuilderRegistry;
import io.github.loom.planner.core.support.PropellerFactory;
import io.github.loom.planner.core.support.RuleBasedConfidenceScorer;
import io.github.loom.planner.core.support.DefaultToolRegistry;
import io.github.loom.planner.sdk.api.Propeller;
import io.github.loom.planner.sdk.api.PropellerBuilder;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.api.ToolRegistry;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.RunResult;
import io.github.loom.planner.sdk.model.context.ContextEntry;
import io.github.loom.planner.sdk.model.context.ContextLayer;
import io.github.loom.planner.sdk.model.ToolResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultLoomEngineTest {

    @Test
    void shouldCompleteWithSingleTool() {
        LoomProperties properties = new LoomProperties();
        ToolRegistry<Map<String, Object>> tools = toolRegistry(successTool());
        DefaultLoomEngine engine = engine(properties, tools);

        RunResult<?> result = engine.execute(
                PlanRequest.of("测试目标", Map.of(), 0, 3),
                Map.of()
        );

        assertEquals("SUCCESS", result.terminalReason());
        assertEquals(1.0F, result.metrics().completion());
        assertTrue(result.trace().stream().anyMatch(event -> "TOOL_SUCCEEDED".equals(event.type())));
    }

    @Test
    void shouldAttachReportValidationToRunResult() {
        LoomProperties properties = new LoomProperties();
        ToolRegistry<Map<String, Object>> tools = toolRegistry(successTool());
        DefaultLoomEngine engine = engine(properties, tools);

        RunResult<?> result = engine.execute(
                PlanRequest.of("测试目标", Map.of(), 0, 3),
                Map.of()
        );

        assertNotNull(result.reportValidation());
        assertTrue(result.reportValidation().evidenceCount() > 0);
        assertTrue(result.trace().stream().anyMatch(event -> "REPORT_VALIDATED".equals(event.type())));
    }

    @Test
    void shouldAttachContextLedgerSnapshotToRunResult() {
        LoomProperties properties = new LoomProperties();
        ToolRegistry<Map<String, Object>> tools = toolRegistry(successTool());
        DefaultLoomEngine engine = engine(properties, tools);

        RunResult<?> result = engine.execute(
                PlanRequest.of("测试目标", Map.of(), 0, 3),
                Map.of()
        );

        List<ContextLayer> layers = result.contextEntries().stream()
                .map(ContextEntry::layer)
                .distinct()
                .toList();
        assertTrue(layers.contains(ContextLayer.INTERACTION));
        assertTrue(layers.contains(ContextLayer.INTENT));
        assertTrue(layers.contains(ContextLayer.PLANNING));
        assertTrue(layers.contains(ContextLayer.EXECUTION));
        assertTrue(layers.contains(ContextLayer.RESOURCE));
        assertNotNull(result.intents());
    }

    @Test
    void shouldExpandTemplateIntoDeterministicSubPlans() {
        LoomProperties properties = new LoomProperties();
        ToolRegistry<Map<String, Object>> tools = toolRegistry(successTool());
        DefaultLoomEngine engine = engine(properties, tools);

        RunResult<?> result = engine.execute(
                PlanRequest.of("分析产品竞争力", Map.of(), 0, 3),
                Map.of()
        );

        long subPlanEvents = result.trace().stream()
                .filter(event -> "SUBPLAN_FINISHED".equals(event.type()))
                .count();
        assertEquals("SUCCESS", result.terminalReason());
        assertTrue(subPlanEvents >= 4);
    }

    @Test
    void shouldFallbackToNextTool() {
        LoomProperties properties = new LoomProperties();
        properties.setToolMaxAttempts(1);
        ToolRegistry<Map<String, Object>> tools = toolRegistry(failingTool(), successTool());
        DefaultLoomEngine engine = engine(properties, tools);

        RunResult<?> result = engine.execute(
                PlanRequest.of("工具切换", Map.of(), 0, 3),
                Map.of()
        );

        assertEquals("SUCCESS", result.terminalReason());
        assertTrue(result.trace().stream().anyMatch(event -> "TOOL_FAILED".equals(event.type())));
        assertTrue(result.trace().stream().anyMatch(event -> "TOOL_SUCCEEDED".equals(event.type())));
    }

    private ToolRegistry<Map<String, Object>> toolRegistry(Tool<Map<String, Object>>... tools) {
        ToolRegistry<Map<String, Object>> registry = new DefaultToolRegistry<>();
        for (Tool<Map<String, Object>> tool : tools) {
            registry.register(tool);
        }
        return registry;
    }

    private DefaultLoomEngine engine(LoomProperties properties, ToolRegistry<Map<String, Object>> tools) {
        PropellerBuilderRegistry<Map<String, Object>> builders = new PropellerBuilderRegistry<>();
        builders.register(new PropellerBuilder<>() {
            @Override public String name() { return "test-builder"; }
            @Override public int priority() { return 10; }
            @Override public boolean matches(Plan<Map<String, Object>> plan) { return true; }
            @Override
            public Propeller<Map<String, Object>> build(
                    Plan<Map<String, Object>> plan,
                    ToolRegistry<Map<String, Object>> toolRegistry
            ) {
                List<Tool<Map<String, Object>>> selected = toolRegistry.resolve(plan);
                if (selected.isEmpty()) {
                    return null;
                }
                return new Propeller<>() {
                    @Override public String name() { return "test-propeller"; }
                    @Override public String goal() { return plan.name(); }
                    @Override public Set<String> tags() { return Set.of("initial"); }
                    @Override public List<Tool<Map<String, Object>>> pendingTools() { return selected; }
                    @Override public float progressWeight() { return 1.0F; }
                    @Override public int priority() { return 10; }
                };
            }
        });

        PropellerFactory<Map<String, Object>> factory = new PropellerFactory<>(builders, tools);
        ConfidenceScorer scorer = new RuleBasedConfidenceScorer();
        RuleBasedPlanner<Map<String, Object>> planner =
                new RuleBasedPlanner<>(factory, scorer, properties);

        DefaultPlanBlockerChain<Map<String, Object>> planBlockers = new DefaultPlanBlockerChain<>(List.of(
                new PlanResourceGuard<>(properties.getMaxCost()),
                new PlanConfidenceGuard<>(properties.getMinCandidateConfidence()),
                new PlanErrorLimitBlocker<>(properties.getMaxFailureCount())
        ));
        DefaultToolBlockerChain<Map<String, Object>> toolBlockers = new DefaultToolBlockerChain<>(List.of(
                new ToolRetryBlocker<>(properties.getToolMaxAttempts()),
                new ToolFallbackBlocker<>(),
                new ToolHaltBlocker<>()
        ));
        CheckpointStore<String, EngineCheckpoint> store = new InMemoryCheckpointStore<>();

        return new DefaultLoomEngine(
                planner,
                factory,
                planBlockers,
                toolBlockers,
                new NoOpHumanInteractionGateway<>(),
                store,
                properties,
                List.of()
        );
    }

    private Tool<Map<String, Object>> successTool() {
        return new Tool<>() {
            @Override public String name() { return "success-tool"; }
            @Override public Set<String> tags() { return Set.of("initial"); }
            @Override public int priority() { return 0; }
            @Override public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
                return ToolResult.ok("success-tool", "ok", Map.of(), 0.0F);
            }
        };
    }

    private Tool<Map<String, Object>> failingTool() {
        return new Tool<>() {
            @Override public String name() { return "failing-tool"; }
            @Override public Set<String> tags() { return Set.of("initial"); }
            @Override public int priority() { return 10; }
            @Override public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
                return ToolResult.fail("failing-tool", "tool error", 0.0F);
            }
        };
    }
}
