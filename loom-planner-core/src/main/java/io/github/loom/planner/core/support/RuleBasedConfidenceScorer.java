package io.github.loom.planner.core.support;

import io.github.loom.planner.sdk.api.Propeller;
import io.github.loom.planner.sdk.model.PlanRequest;

import java.util.List;
import java.util.Map;

public class RuleBasedConfidenceScorer implements ConfidenceScorer {

    @Override
    public float score(PlanRequest request, Propeller<?> propeller, Object context) {
        float score = 0.85F;
        if (propeller.tags().contains("fallback")) {
            score -= 0.15F;
        }
        if (propeller.tags().contains("risky")) {
            score -= 0.20F;
        }
        if (context instanceof Map<?, ?> map && map.get("failureHistory") instanceof List<?> failures && !failures.isEmpty()) {
            score -= 0.08F;
        }
        return Math.max(0.05F, Math.min(0.95F, score));
    }
}
