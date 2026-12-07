package io.github.loom.planner.core.planner;

import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.core.llm.LLMPlanService;
import io.github.loom.planner.core.support.ConfidenceScorer;
import io.github.loom.planner.core.support.PropellerFactory;
import io.github.loom.planner.sdk.api.PlanTemplateRegistry;
import io.github.loom.planner.sdk.api.Planner;
import io.github.loom.planner.sdk.decision.PlanDecision;
import io.github.loom.planner.sdk.model.Metrics;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.StepResult;

import java.util.List;
import java.util.Map;

public class LLMBasePlanner extends AbstractPlanner<Map<String, Object>> {

    private final LLMPlanService planService;

    public LLMBasePlanner(
            PropellerFactory<Map<String, Object>> propellerFactory,
            ConfidenceScorer scorer,
            LoomProperties properties,
            PlanTemplateRegistry<Map<String, Object>> templateRegistry,
            LLMPlanService planService
    ) {
        this(propellerFactory, scorer, properties, templateRegistry, planService, null);
    }

    public LLMBasePlanner(
            PropellerFactory<Map<String, Object>> propellerFactory,
            ConfidenceScorer scorer,
            LoomProperties properties,
            PlanTemplateRegistry<Map<String, Object>> templateRegistry,
            LLMPlanService planService,
            Planner<Map<String, Object>> planOwner
    ) {
        super(propellerFactory, scorer, properties, templateRegistry, planOwner);
        this.planService = planService;
    }

    @Override
    public List<Plan<Map<String, Object>>> expand(Plan<Map<String, Object>> plan, int count) {
        List<Plan<Map<String, Object>>> llmPlans = expandByLlm(plan, count);
        if (!llmPlans.isEmpty()) {
            return llmPlans;
        }
        return super.expand(plan, count);
    }

    public List<Plan<Map<String, Object>>> expandByLlm(Plan<Map<String, Object>> plan, int count) {
        List<Plan<Map<String, Object>>> llmPlans = planService.expand(plan, count);
        if (!llmPlans.isEmpty()) {
            markTemplate(plan);
            for (Plan<Map<String, Object>> child : llmPlans) {
                child.record("LLM_EXPANDED", child.name(), child.metrics());
            }
        }
        return llmPlans;
    }

    @Override
    public PlanDecision<Map<String, Object>> decide(
            Plan<Map<String, Object>> plan,
            StepResult lastResult,
            Map<String, Object> context,
            Metrics metrics
    ) {
        PlanDecision<Map<String, Object>> decision = decideByLlm(plan, lastResult, metrics);
        if (decision != null) {
            return decision;
        }
        return super.decide(plan, lastResult, context, metrics);
    }

    public PlanDecision<Map<String, Object>> decideByLlm(
            Plan<Map<String, Object>> plan,
            StepResult lastResult,
            Metrics metrics
    ) {
        if (!lastResult.success()) {
            PlanDecision<Map<String, Object>> decision = planService.decide(plan, lastResult, metrics);
            if (decision != null) {
                plan.record("LLM_DECISION", decision.action().name(), metrics);
                return decision;
            }
        }
        return null;
    }
}
