package io.github.loom.planner.sdk.model.report;

import java.util.List;
import java.util.Set;

public record Claim(
        String id,
        String text,
        ClaimKind kind,
        float confidence,
        List<String> evidenceIds,
        Set<String> flags
) {

    public Claim {
        text = text == null ? "" : text;
        kind = kind == null ? ClaimKind.FACT : kind;
        evidenceIds = evidenceIds == null ? List.of() : List.copyOf(evidenceIds);
        flags = flags == null ? Set.of() : Set.copyOf(flags);
    }

    public static Claim of(
            String id,
            String text,
            ClaimKind kind,
            float confidence,
            List<String> evidenceIds,
            Set<String> flags
    ) {
        return new Claim(id, text, kind, confidence, evidenceIds, flags);
    }
}
