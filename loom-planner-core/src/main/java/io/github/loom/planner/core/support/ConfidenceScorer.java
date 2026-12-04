package io.github.loom.planner.core.support;

import io.github.loom.planner.sdk.api.Propeller;
import io.github.loom.planner.sdk.model.PlanRequest;

public interface ConfidenceScorer {

    float score(PlanRequest request, Propeller<?> propeller, Object context);
}
