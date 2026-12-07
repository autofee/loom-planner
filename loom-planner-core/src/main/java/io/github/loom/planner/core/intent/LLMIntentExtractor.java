package io.github.loom.planner.core.intent;

import io.github.loom.planner.core.llm.LLMPlanService;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.intent.IntentSet;

import java.util.Map;

public class LLMIntentExtractor implements IntentExtractor {

    private final LLMPlanService planService;

    public LLMIntentExtractor(LLMPlanService planService) {
        this.planService = planService;
    }

    @Override
    public IntentSet extract(PlanRequest request, Map<String, Object> context) {
        return planService.extractIntents(request, context);
    }
}
