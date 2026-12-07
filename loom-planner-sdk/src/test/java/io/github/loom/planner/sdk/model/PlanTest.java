package io.github.loom.planner.sdk.model;

import io.github.loom.planner.sdk.api.Planner;
import io.github.loom.planner.sdk.decision.PlanDecision;
import io.github.loom.planner.sdk.model.intent.Deliverable;
import io.github.loom.planner.sdk.model.intent.Intent;
import io.github.loom.planner.sdk.model.intent.IntentKind;
import io.github.loom.planner.sdk.model.intent.IntentSet;
import io.github.loom.planner.sdk.model.intent.IntentSource;
import io.github.loom.planner.sdk.model.intent.IntentStatus;
import io.github.loom.planner.sdk.model.Metrics;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanInitPolicy;
import io.github.loom.planner.sdk.model.PlanRequest;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlanTest {

    @Test
    void shouldInitializePendingPlansByDepthAndCount() {
        StubPlanner planner = new StubPlanner();
        Plan<Map<String, Object>> root = planner.plan(
                PlanRequest.of("目标", Map.of(), 0, 3),
                new java.util.HashMap<>()
        );

        root.initializePendingPlans(2, 2);

        assertEquals(2, root.pendingPlans().size());
        for (Plan<Map<String, Object>> child : root.pendingPlans()) {
            assertEquals(1, child.depth());
            assertEquals(2, child.pendingPlans().size());
            for (Plan<Map<String, Object>> grandChild : child.pendingPlans()) {
                assertEquals(2, grandChild.depth());
                assertTrue(grandChild.isUndetermined());
            }
        }
    }

    @Test
    void shouldRollbackToAnchor() {
        StubPlanner planner = new StubPlanner();
        Plan<Map<String, Object>> root = planner.plan(
                PlanRequest.of("目标", Map.of(), 0, 3),
                new java.util.HashMap<>()
        );

        root.advance();
        root.markAnchor("anchor-a");
        root.advance();

        Plan<Map<String, Object>> target = root.rollbackToAnchor("anchor-a");

        assertSame(root, target);
        assertEquals(1, root.currentIndex());
    }

    @Test
    void shouldCarryIntentSetsAndSubPlansMode() {
        StubPlanner planner = new StubPlanner();
        Plan<Map<String, Object>> root = planner.plan(
                PlanRequest.of("目标", Map.of(), 0, 3),
                new java.util.HashMap<>()
        );

        assertNotNull(root.metaIntent());
        assertTrue(root.metaIntent().id().startsWith("meta."));
        assertEquals(Plan.SubPlansMode.STRICT_SEQUENCE, root.subPlansMode());
        assertEquals(Plan.SubPlansMode.Dependency.STRICT_SEQUENCE, root.subPlansMode().dependency());
        assertEquals(Plan.SubPlansMode.Schedule.SEQUENTIAL, root.subPlansMode().schedule());
        assertEquals(Plan.SubPlansMode.FailurePolicy.CANCEL_REST, root.subPlansMode().failurePolicy());

        Intent primary = Intent.reportIntent("meta.custom", "报告", Deliverable.report(List.of()));
        Intent constraint = new Intent(
                "intent.constraint", "技术约束", "", IntentKind.CONSTRAINT,
                IntentSource.RULE, IntentStatus.CANDIDATE, 0.8F,
                new Deliverable("constraint.tech", "context.tech", List.of()),
                List.of(), Set.of(), primary.id()
        );
        Intent goal = new Intent(
                "intent.goal", "趋势分析", "", IntentKind.GOAL,
                IntentSource.RULE, IntentStatus.CANDIDATE, 0.8F,
                new Deliverable("report.section.trend", "report.trend", List.of()),
                List.of(), Set.of(), primary.id()
        );
        root.applyIntentSet(new IntentSet(primary.id(), List.of(primary, constraint, goal)));

        assertSame(primary, root.metaIntent());
        assertEquals(1, root.supportIntents().size());
        assertEquals(1, root.goalIntents().size());

        root.setSubPlansMode(Plan.SubPlansMode.PARALLEL_INDEPENDENT);
        assertEquals(Plan.SubPlansMode.PARALLEL_INDEPENDENT, root.subPlansMode());
        assertTrue(root.subPlansMode().isParallel());
    }

    private static final class StubPlanner implements Planner<Map<String, Object>> {

        @Override
        public Plan<Map<String, Object>> plan(PlanRequest request, Map<String, Object> context) {
            Plan<Map<String, Object>> root = Plan.undetermined(
                    request.masterGoal(), request, this, context, null, PlanInitPolicy.of(0, 2)
            );
            root.replacePendingPlans(expand(root, 2));
            return root;
        }

        @Override
        public List<Plan<Map<String, Object>>> expand(Plan<Map<String, Object>> plan, int count) {
            List<Plan<Map<String, Object>>> children = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                children.add(Plan.undetermined(
                        "child-" + i,
                        plan.request(),
                        this,
                        plan.context(),
                        plan,
                        plan.initPolicy()
                ));
            }
            return children;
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
