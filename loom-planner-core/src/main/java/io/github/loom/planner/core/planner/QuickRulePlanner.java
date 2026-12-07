package io.github.loom.planner.core.planner;

import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.core.support.ConfidenceScorer;
import io.github.loom.planner.core.support.PropellerFactory;
import io.github.loom.planner.sdk.api.PlanTemplateRegistry;
import io.github.loom.planner.sdk.api.Planner;
import io.github.loom.planner.sdk.decision.PlanDecision;
import io.github.loom.planner.sdk.model.context.ContextLedger;
import io.github.loom.planner.sdk.model.Metrics;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.StepResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class QuickRulePlanner<C> extends RuleBasedPlanner<C> {

    public static final String COGNITION_SETUP_NAME = "设定思维认知";
    public static final String SKIP_COGNITION_KEY = "loom.skipCognitionSetup";
    public static final String SELECTED_STEP_KEY = "loom.quickRuleStep";

    public static final List<String> ROOT_PLAN_NAMES = List.of(
            "补齐上下文",
            "提取补充意图",
            COGNITION_SETUP_NAME,
            "分析拆解意图",
            "制定整体计划",
            "编写总结汇报"
    );

    public QuickRulePlanner(
            PropellerFactory<C> propellerFactory,
            ConfidenceScorer scorer,
            LoomProperties properties
    ) {
        this(propellerFactory, scorer, properties, AbstractPlanner.defaultTemplateRegistry(), null);
    }

    public QuickRulePlanner(
            PropellerFactory<C> propellerFactory,
            ConfidenceScorer scorer,
            LoomProperties properties,
            PlanTemplateRegistry<C> templateRegistry
    ) {
        this(propellerFactory, scorer, properties, templateRegistry, null);
    }

    public QuickRulePlanner(
            PropellerFactory<C> propellerFactory,
            ConfidenceScorer scorer,
            LoomProperties properties,
            PlanTemplateRegistry<C> templateRegistry,
            Planner<C> planOwner
    ) {
        super(propellerFactory, scorer, properties, templateRegistry, planOwner);
    }

    @Override
    public List<Plan<C>> expand(Plan<C> plan, int count) {
        if (plan == null || plan.isDetermined() || plan.parentPlan() != null) {
            return List.of();
        }

        List<String> names = rootPlanNames(plan);
        recordCognition(plan, names);
        markTemplate(plan);
        plan.record("QUICK_RULE_EXPANDED", "根计划展开为" + names.size() + "步", plan.metrics());

        List<Plan<C>> children = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            PlanRequest childRequest = PlanRequest.of(
                    name,
                    plan.request().inputs(),
                    plan.depth() + 1,
                    plan.request().topK()
            );
            Plan<C> child = Plan.undetermined(
                    name,
                    childRequest,
                    planOwner(),
                    plan.context(),
                    plan,
                    plan.initPolicy()
            );
            child.setConfidence(Math.max(0.05F, 0.95F - i * 0.02F));
            child.setEstimatedCost(1.0F + i * 0.5F);
            children.add(child);
        }
        return children;
    }

    private void recordCognition(Plan<C> plan, List<String> names) {
        if (!names.contains(COGNITION_SETUP_NAME) || !(plan.context() instanceof Map<?, ?> raw)) {
            return;
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> map = (Map<String, Object>) raw;
        ContextLedger.getOrCreate(map).recordCognition(
                "meta.cognition." + plan.id(),
                "设定思维认知步骤已加入根计划",
                "QuickRulePlanner"
        );
    }

    private List<String> rootPlanNames(Plan<C> plan) {
        boolean skipCognition = plan.context() instanceof Map<?, ?> map
                && Boolean.TRUE.equals(map.get(SKIP_COGNITION_KEY));
        List<String> names = skipCognition
                ? ROOT_PLAN_NAMES.stream()
                        .filter(name -> !COGNITION_SETUP_NAME.equals(name))
                        .toList()
                : ROOT_PLAN_NAMES;

        Object selected = plan.request().inputs().get(SELECTED_STEP_KEY);
        if (selected == null && plan.context() instanceof Map<?, ?> map) {
            selected = map.get(SELECTED_STEP_KEY);
        }
        if (selected instanceof String step && names.contains(step)) {
            return List.of(step);
        }
        return names;
    }

    @Override
    public PlanDecision<C> decide(
            Plan<C> plan,
            StepResult lastResult,
            C context,
            Metrics metrics
    ) {
        PlanDecision<C> control = decideControlKeys(plan, context);
        return control == null ? PlanDecision.none() : control;
    }
}
