package io.github.loom.planner.core.planner;

import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.core.intent.HybridIntentExtractor;
import io.github.loom.planner.core.intent.IntentExtractor;
import io.github.loom.planner.core.intent.LLMIntentExtractor;
import io.github.loom.planner.core.intent.RuleBasedIntentExtractor;
import io.github.loom.planner.core.llm.LLMPlanService;
import io.github.loom.planner.core.support.ConfidenceScorer;
import io.github.loom.planner.core.support.PropellerFactory;
import io.github.loom.planner.sdk.api.PlanTemplateRegistry;
import io.github.loom.planner.sdk.model.context.ContextLedger;
import io.github.loom.planner.sdk.api.Planner;
import io.github.loom.planner.sdk.decision.PlanDecision;
import io.github.loom.planner.sdk.decision.PlanDecisionAction;
import io.github.loom.planner.sdk.model.Metrics;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.StepResult;
import io.github.loom.planner.sdk.model.intent.IntentSet;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MainPlanner implements Planner<Map<String, Object>> {

    public static final String NAME = "mainPlanner";
    public static final String RESET_KEY = AbstractPlanner.RESET_KEY;
    public static final String SWITCH_PLAN_KEY = AbstractPlanner.SWITCH_PLAN_KEY;
    public static final String ROLLBACK_ANCHOR_KEY = AbstractPlanner.ROLLBACK_ANCHOR_KEY;

    private final QuickRulePlanner<Map<String, Object>> quickRulePlanner;
    private final LLMBasePlanner llmBasePlanner;
    private final HoldbackRulePlanner<Map<String, Object>> holdbackRulePlanner;
    private final IntentExtractor intentExtractor;

    public MainPlanner(
            PropellerFactory<Map<String, Object>> propellerFactory,
            ConfidenceScorer scorer,
            LoomProperties properties,
            LLMPlanService llmPlanService
    ) {
        this(propellerFactory, scorer, properties, AbstractPlanner.defaultTemplateRegistry(), llmPlanService);
    }

    public MainPlanner(
            PropellerFactory<Map<String, Object>> propellerFactory,
            ConfidenceScorer scorer,
            LoomProperties properties,
            PlanTemplateRegistry<Map<String, Object>> templateRegistry,
            LLMPlanService llmPlanService
    ) {
        this(
                propellerFactory,
                scorer,
                properties,
                templateRegistry,
                llmPlanService,
                new HybridIntentExtractor(
                        new RuleBasedIntentExtractor(),
                        new LLMIntentExtractor(llmPlanService)
                )
        );
    }

    public MainPlanner(
            PropellerFactory<Map<String, Object>> propellerFactory,
            ConfidenceScorer scorer,
            LoomProperties properties,
            PlanTemplateRegistry<Map<String, Object>> templateRegistry,
            LLMPlanService llmPlanService,
            IntentExtractor intentExtractor
    ) {
        this.quickRulePlanner = new QuickRulePlanner<>(
                propellerFactory, scorer, properties, templateRegistry, this
        );
        this.llmBasePlanner = new LLMBasePlanner(
                propellerFactory, scorer, properties, templateRegistry, llmPlanService, this
        );
        this.holdbackRulePlanner = new HoldbackRulePlanner<>(
                propellerFactory, scorer, properties, templateRegistry, this
        );
        this.intentExtractor = intentExtractor == null ? new RuleBasedIntentExtractor() : intentExtractor;
    }

    @Override
    public Plan<Map<String, Object>> plan(PlanRequest request, Map<String, Object> context) {
        Map<String, Object> workingContext = context == null ? new LinkedHashMap<>() : context;
        IntentSet intents = intentExtractor.extract(request, workingContext);
        workingContext.put(IntentSet.CONTEXT_KEY, intents);
        ContextLedger.getOrCreate(workingContext).recordIntent(
                "report.intents",
                intents.summary(),
                intentExtractor.getClass().getSimpleName()
        );
        Plan<Map<String, Object>> root = quickRulePlanner.plan(request, workingContext);
        root.applyIntentSet(intents);
        return root;
    }

    @Override
    public List<Plan<Map<String, Object>>> expand(Plan<Map<String, Object>> plan, int count) {
        List<Plan<Map<String, Object>>> quickPlans = quickRulePlanner.expand(plan, count);
        if (!quickPlans.isEmpty()) {
            recordStage(plan, "expand:QUICK_RULE");
            return quickPlans;
        }

        List<Plan<Map<String, Object>>> llmPlans = llmBasePlanner.expandByLlm(plan, count);
        if (!llmPlans.isEmpty()) {
            recordStage(plan, "expand:LLM");
            return llmPlans;
        }

        List<Plan<Map<String, Object>>> holdbackPlans = holdbackRulePlanner.expand(plan, count);
        recordStage(plan, "expand:HOLDBACK_RULE");
        return holdbackPlans;
    }

    @Override
    public PlanDecision<Map<String, Object>> decide(
            Plan<Map<String, Object>> plan,
            StepResult lastResult,
            Map<String, Object> context,
            Metrics metrics
    ) {
        PlanDecision<Map<String, Object>> quickDecision =
                quickRulePlanner.decide(plan, lastResult, context, metrics);
        if (quickDecision.action() != PlanDecisionAction.NONE) {
            return recordDecision(plan, "QUICK_RULE", quickDecision);
        }

        if (!lastResult.success()) {
            PlanDecision<Map<String, Object>> llmDecision =
                    llmBasePlanner.decideByLlm(plan, lastResult, metrics);
            if (llmDecision != null) {
                return recordDecision(plan, "LLM", llmDecision);
            }
        }

        return recordDecision(
                plan,
                "HOLDBACK_RULE",
                holdbackRulePlanner.decide(plan, lastResult, context, metrics)
        );
    }

    public QuickRulePlanner<Map<String, Object>> quickRulePlanner() {
        return quickRulePlanner;
    }

    public LLMBasePlanner llmBasePlanner() {
        return llmBasePlanner;
    }

    public HoldbackRulePlanner<Map<String, Object>> holdbackRulePlanner() {
        return holdbackRulePlanner;
    }

    public IntentExtractor intentExtractor() {
        return intentExtractor;
    }

    private PlanDecision<Map<String, Object>> recordDecision(
            Plan<Map<String, Object>> plan,
            String stage,
            PlanDecision<Map<String, Object>> decision
    ) {
        recordStage(plan, "decide:" + stage + ":" + decision.action().name());
        return decision;
    }

    private void recordStage(Plan<Map<String, Object>> plan, String stage) {
        if (plan == null) {
            return;
        }
        plan.record("MAIN_PLANNER", stage, plan.metrics());
        ContextLedger.getOrCreate(plan.context()).recordPlanning(
                "planner.stage." + plan.id(),
                stage,
                "MainPlanner"
        );
    }
}
