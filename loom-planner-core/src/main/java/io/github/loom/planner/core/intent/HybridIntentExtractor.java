package io.github.loom.planner.core.intent;

import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.intent.Intent;
import io.github.loom.planner.sdk.model.intent.IntentSet;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class HybridIntentExtractor implements IntentExtractor {

    private final IntentExtractor ruleExtractor;
    private final IntentExtractor llmExtractor;

    public HybridIntentExtractor(IntentExtractor ruleExtractor, IntentExtractor llmExtractor) {
        this.ruleExtractor = ruleExtractor;
        this.llmExtractor = llmExtractor;
    }

    @Override
    public IntentSet extract(PlanRequest request, Map<String, Object> context) {
        IntentSet ruleSet = ruleExtractor.extract(request, context);
        IntentSet llmSet = llmExtractor == null
                ? IntentSet.empty()
                : llmExtractor.extract(request, context);

        List<Intent> merged = new ArrayList<>(ruleSet.intents());
        for (Intent intent : llmSet.intents()) {
            if (containsName(merged, intent.name())) {
                continue;
            }
            merged.add(intent);
        }
        return new IntentSet(ruleSet.primaryIntentId(), merged);
    }

    private boolean containsName(List<Intent> intents, String name) {
        if (name == null || name.isBlank()) {
            return true;
        }
        String target = name.toLowerCase(Locale.ROOT);
        for (Intent intent : intents) {
            if (intent.name().equalsIgnoreCase(target)) {
                return true;
            }
        }
        return false;
    }
}
