package io.github.loom.planner.core.planner;

import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.core.planner.template.DefaultPlanTemplateRegistry;
import io.github.loom.planner.core.support.ConfidenceScorer;
import io.github.loom.planner.core.support.PropellerFactory;
import io.github.loom.planner.core.support.TopKSelector;
import io.github.loom.planner.sdk.api.PlanTemplate;
import io.github.loom.planner.sdk.api.PlanTemplateRegistry;
import io.github.loom.planner.sdk.api.Planner;
import io.github.loom.planner.sdk.model.context.ContextLedger;
import io.github.loom.planner.sdk.api.Propeller;
import io.github.loom.planner.sdk.decision.PlanDecision;
import io.github.loom.planner.sdk.model.Metrics;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanInitPolicy;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.PropellerBuildResult;
import io.github.loom.planner.sdk.model.StepResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public abstract class AbstractPlanner<C> implements Planner<C> {

    public static final String RESET_KEY = "loom.resetPlan";
    public static final String SWITCH_PLAN_KEY = "loom.switchPlan";
    public static final String ROLLBACK_ANCHOR_KEY = "loom.rollbackAnchor";
    protected static final String TEMPLATE_PREFIX = "loom.templatePlan.";

    protected final PropellerFactory<C> propellerFactory;
    protected final ConfidenceScorer scorer;
    protected final LoomProperties properties;
    protected final PlanTemplateRegistry<C> templateRegistry;
    protected final TopKSelector<C> selector = new TopKSelector<>();
    private final Planner<C> planOwner;

    protected AbstractPlanner(
            PropellerFactory<C> propellerFactory,
            ConfidenceScorer scorer,
            LoomProperties properties,
            PlanTemplateRegistry<C> templateRegistry
    ) {
        this(propellerFactory, scorer, properties, templateRegistry, null);
    }

    protected AbstractPlanner(
            PropellerFactory<C> propellerFactory,
            ConfidenceScorer scorer,
            LoomProperties properties,
            PlanTemplateRegistry<C> templateRegistry,
            Planner<C> planOwner
    ) {
        this.propellerFactory = propellerFactory;
        this.scorer = scorer;
        this.properties = properties;
        this.templateRegistry = templateRegistry == null ? defaultTemplateRegistry() : templateRegistry;
        this.planOwner = planOwner == null ? this : planOwner;
    }

    protected Planner<C> planOwner() {
        return planOwner;
    }

    @SuppressWarnings("unchecked")
    protected static <C> PlanTemplateRegistry<C> defaultTemplateRegistry() {
        DefaultPlanTemplateRegistry<C> registry = new DefaultPlanTemplateRegistry<>();
        registry.register((PlanTemplate<C>) io.github.loom.planner.core.planner.template
                .DefaultPlanTemplate.swot());
        return registry;
    }

    @Override
    public Plan<C> plan(PlanRequest request, C context) {
        PlanInitPolicy policy = PlanInitPolicy.of(
                properties.getPendingPlanInitDepth(),
                properties.getPendingPlanInitCount()
        );
        return Plan.undetermined(
                request.masterGoal(),
                request,
                planOwner(),
                context,
                null,
                policy
        );
    }

    @Override
    public List<Plan<C>> expand(Plan<C> plan, int count) {
        Plan<C> templated = expandByTemplate(plan);
        return templated == null ? expandWithoutTemplate(plan, count) : List.of(templated);
    }

    protected Plan<C> expandByTemplate(Plan<C> plan) {
        PlanTemplate<C> template = templateRegistry.findMatching(plan);
        if (template == null) {
            return null;
        }
        Plan<C> built = template.build(plan, propellerFactory.toolRegistry());
        if (built == null) {
            return null;
        }
        markTemplate(plan);
        built.record("TEMPLATE_EXPANDED", template.name(), built.metrics());
        return built;
    }

    @Override
    public PlanDecision<C> decide(
            Plan<C> plan,
            StepResult lastResult,
            C context,
            Metrics metrics
    ) {
        PlanDecision<C> control = decideControlKeys(plan, context);
        if (control != null) {
            return control;
        }
        PlanDecision<C> templateFailure = decideTemplateFailure(plan, lastResult);
        if (templateFailure != null) {
            return templateFailure;
        }
        if (metrics.failureCount() >= properties.getMaxFailureCount()) {
            return PlanDecision.resetPlan("失败次数达到重置阈值");
        }
        if (!lastResult.success()) {
            Plan<C> sibling = nextSibling(plan);
            if (sibling != null) {
                return PlanDecision.switchPlan(sibling.id(), "当前计划失败，切换同级计划 " + sibling.name());
            }
            return PlanDecision.resetPlan("当前计划失败且无同级计划可切换");
        }

        return PlanDecision.none();
    }

    protected PlanDecision<C> decideControlKeys(Plan<C> plan, C context) {
        if (context instanceof Map<?, ?> map) {
            if (map.containsKey(SWITCH_PLAN_KEY)) {
                Object raw = map.get(SWITCH_PLAN_KEY);
                map.remove(SWITCH_PLAN_KEY);
                return PlanDecision.switchPlan(String.valueOf(raw), "运行时切换到计划 " + raw);
            }
            if (map.containsKey(ROLLBACK_ANCHOR_KEY)) {
                Object raw = map.get(ROLLBACK_ANCHOR_KEY);
                map.remove(ROLLBACK_ANCHOR_KEY);
                return PlanDecision.rollback(String.valueOf(raw), "运行时回退到埋点 " + raw);
            }
            if (Boolean.TRUE.equals(map.remove(RESET_KEY))) {
                return PlanDecision.resetPlan("运行时请求重置计划");
            }
        }
        return null;
    }

    protected PlanDecision<C> decideTemplateFailure(Plan<C> plan, StepResult lastResult) {
        if (!lastResult.success() && clearTemplateMark(plan)) {
            if (!plan.pendingPlans().isEmpty()) {
                return PlanDecision.resetPlan("模板计划失败，切换到候选计划并重置");
            }
            return PlanDecision.expand(
                    expandWithoutTemplate(plan, properties.getTopK()),
                    "模板计划失败，回退常规细化"
            );
        }
        return null;
    }

    protected List<Plan<C>> expandWithoutTemplate(Plan<C> plan, int count) {
        PropellerBuildResult<C> build = propellerFactory.generateByPlan(plan);
        if (build.buildable()) {
            List<Plan<C>> children = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                PropellerBuildResult<C> nextBuild = propellerFactory.generateByPlan(plan);
                if (!nextBuild.buildable()) {
                    break;
                }
                children.add(determinedPlan(plan, nextBuild.propeller(), 1.0F - i * 0.05F, "BUILDER"));
            }
            if (!children.isEmpty()) {
                return selector.select(children, properties.getTopK(), properties.getMinCandidateConfidence());
            }
        }

        List<Plan<C>> children = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            children.add(undeterminedPlan(plan, "细化-" + plan.name() + "-" + (i + 1), i));
        }
        return selector.select(children, properties.getTopK(), properties.getMinCandidateConfidence());
    }

    @SuppressWarnings("unchecked")
    protected void markTemplate(Plan<C> plan) {
        if (plan.context() instanceof Map<?, ?> map) {
            ContextLedger.getOrCreate((Map<String, Object>) map)
                    .setFlag(plan.id(), "templateExpanded", true);
        }
    }

    @SuppressWarnings("unchecked")
    protected boolean clearTemplateMark(Plan<C> plan) {
        if (!(plan.context() instanceof Map<?, ?> map)) {
            return false;
        }
        return ContextLedger.getOrCreate((Map<String, Object>) map)
                .clearFlag(plan.id(), "templateExpanded");
    }

    protected Plan<C> determinedPlan(
            Plan<C> parent,
            Propeller<C> propeller,
            float factor,
            String source
    ) {
        PlanRequest childRequest = PlanRequest.of(
                propeller.goal(),
                parent.request().inputs(),
                parent.depth() + 1,
                parent.request().topK()
        );
        Plan<C> child = Plan.determined(
                source + ":" + propeller.name(),
                childRequest,
                planOwner(),
                parent.context(),
                propeller,
                parent,
                parent.initPolicy()
        );
        child.setConfidence(scorer.score(childRequest, propeller, parent.context()) * factor);
        child.setEstimatedCost(propeller.pendingTools().size() * 3.0F);
        return child;
    }

    protected Plan<C> undeterminedPlan(Plan<C> parent, String name, int ordinal) {
        PlanRequest childRequest = PlanRequest.of(
                name,
                parent.request().inputs(),
                parent.depth() + 1,
                parent.request().topK()
        );
        Plan<C> child = Plan.undetermined(
                name,
                childRequest,
                planOwner(),
                parent.context(),
                parent,
                parent.initPolicy()
        );
        child.setConfidence(Math.max(0.05F, 0.8F - ordinal * 0.05F));
        child.setEstimatedCost(3.0F);
        return child;
    }

    protected Plan<C> nextSibling(Plan<C> plan) {
        Plan<C> parent = plan.parentPlan();
        if (parent == null || parent.pendingPlans().size() < 2) {
            return null;
        }
        List<Plan<C>> siblings = parent.pendingPlans();
        int index = -1;
        for (int i = 0; i < siblings.size(); i++) {
            if (siblings.get(i).id().equals(plan.id())) {
                index = i;
                break;
            }
        }
        if (index < 0 || index == siblings.size() - 1) {
            return null;
        }
        return siblings.get(index + 1);
    }
}
