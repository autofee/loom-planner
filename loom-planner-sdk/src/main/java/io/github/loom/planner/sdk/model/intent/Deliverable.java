package io.github.loom.planner.sdk.model.intent;

import java.util.List;

public record Deliverable(
        String type,
        String proof,
        List<String> acceptanceCriteria
) {

    public Deliverable {
        type = type == null ? "" : type;
        proof = proof == null ? "" : proof;
        acceptanceCriteria = acceptanceCriteria == null ? List.of() : List.copyOf(acceptanceCriteria);
    }

    public boolean deliverable() {
        return !type.isBlank();
    }

    public static Deliverable report(List<String> acceptanceCriteria) {
        return new Deliverable("report", "reportValidation.passed", acceptanceCriteria);
    }
}
