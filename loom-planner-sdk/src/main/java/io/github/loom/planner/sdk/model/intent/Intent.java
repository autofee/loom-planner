package io.github.loom.planner.sdk.model.intent;

import java.util.List;
import java.util.Set;

public record Intent(
        String id,
        String name,
        String description,
        IntentKind kind,
        IntentSource source,
        IntentStatus status,
        float confidence,
        Deliverable deliverable,
        List<String> requiredContextKeys,
        Set<String> tags,
        String parentIntentId
) {

    public Intent {
        id = id == null || id.isBlank() ? java.util.UUID.randomUUID().toString() : id;
        name = name == null ? "" : name;
        description = description == null ? "" : description;
        kind = kind == null ? IntentKind.ACTION : kind;
        source = source == null ? IntentSource.CONTEXT : source;
        status = status == null ? IntentStatus.CANDIDATE : status;
        requiredContextKeys = requiredContextKeys == null ? List.of() : List.copyOf(requiredContextKeys);
        tags = tags == null ? Set.of() : Set.copyOf(tags);
        parentIntentId = parentIntentId == null ? "" : parentIntentId;
    }

    public boolean isWish() {
        return status == IntentStatus.WISH || deliverable == null || !deliverable.deliverable();
    }

    public static Intent reportIntent(String id, String name, Deliverable deliverable) {
        return new Intent(
                id,
                name,
                "针对用户输入交付一份合格报告",
                IntentKind.REPORT,
                IntentSource.RULE,
                IntentStatus.CONFIRMED,
                1.0F,
                deliverable,
                List.of(),
                Set.of("primary", "report"),
                null
        );
    }
}
