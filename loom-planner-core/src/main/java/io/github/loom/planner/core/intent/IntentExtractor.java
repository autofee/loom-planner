package io.github.loom.planner.core.intent;

import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.intent.IntentSet;

import java.util.Map;

public interface IntentExtractor {

    IntentSet extract(PlanRequest request, Map<String, Object> context);
}
