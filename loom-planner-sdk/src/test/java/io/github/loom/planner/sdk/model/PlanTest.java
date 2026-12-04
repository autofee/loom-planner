package io.github.loom.planner.sdk.model;

import io.github.loom.planner.sdk.api.Planner;
import io.github.loom.planner.sdk.decision.PlanDecision;
import io.github.loom.planner.sdk.model.Metrics;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanInitPolicy;
import io.github.loom.planner.sdk.model.PlanRequest;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
