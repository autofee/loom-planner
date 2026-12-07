package io.github.loom.planner.sdk.model.intent;

import java.util.ArrayList;
import java.util.List;

public record IntentSet(
        String primaryIntentId,
        List<Intent> intents
) {

    public static final String CONTEXT_KEY = "loom.intents";

    public IntentSet {
        primaryIntentId = primaryIntentId == null ? "" : primaryIntentId;
        intents = intents == null ? List.of() : List.copyOf(intents);
    }

    public static IntentSet empty() {
        return new IntentSet("", List.of());
    }

    public Intent primary() {
        for (Intent intent : intents) {
            if (intent.id().equals(primaryIntentId)) {
                return intent;
            }
        }
        return intents.isEmpty() ? null : intents.get(0);
    }

    public List<Intent> wishes() {
        List<Intent> result = new ArrayList<>();
        for (Intent intent : intents) {
            if (intent.isWish()) {
                result.add(intent);
            }
        }
        return List.copyOf(result);
    }

    public List<Intent> deliverableIntents() {
        List<Intent> result = new ArrayList<>();
        for (Intent intent : intents) {
            if (!intent.isWish()) {
                result.add(intent);
            }
        }
        return List.copyOf(result);
    }

    public String summary() {
        List<String> names = new ArrayList<>();
        for (Intent intent : intents) {
            names.add(intent.name() + "[" + intent.status() + "]");
        }
        return String.join(", ", names);
    }
}
