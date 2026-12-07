package io.github.loom.demo.config;

import io.github.loom.demo.web.PlannerSelection;
import io.github.loom.planner.sdk.decision.PlanDecision;
import io.github.loom.planner.sdk.model.Metrics;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.StepResult;
import io.github.loom.planner.sdk.api.Planner;

import java.util.List;
import java.util.Map;

public class DemoPlannerRouter implements Planner<Map<String, Object>> {

    private final Map<String, Planner<Map<String, Object>>> delegates;
    private final PlannerSelection selection;

    public DemoPlannerRouter(
            Map<String, Planner<Map<String, Object>>> delegates,
            PlannerSelection selection
    ) {
        this.delegates = Map.copyOf(delegates);
        this.selection = selection;
    }

    @Override
    public Plan<Map<String, Object>> plan(PlanRequest request, Map<String, Object> context) {
        return delegate().plan(request, context);
    }

    @Override
    public List<Plan<Map<String, Object>>> expand(Plan<Map<String, Object>> plan, int count) {
        return delegate().expand(plan, count);
    }

    @Override
    public PlanDecision<Map<String, Object>> decide(
            Plan<Map<String, Object>> plan,
            StepResult lastResult,
            Map<String, Object> context,
            Metrics metrics
    ) {
        return delegate().decide(plan, lastResult, context, metrics);
    }

    private Planner<Map<String, Object>> delegate() {
        Planner<Map<String, Object>> selected = delegates.get(selection.current());
        if (selected != null) {
            return selected;
        }
        Planner<Map<String, Object>> fallback = delegates.get(PlannerSelection.DEFAULT);
        if (fallback != null) {
            return fallback;
        }
        return delegates.values().stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("No planner registered"));
    }
}
