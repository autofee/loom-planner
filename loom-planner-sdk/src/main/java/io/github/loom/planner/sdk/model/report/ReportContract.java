package io.github.loom.planner.sdk.model.report;

import java.util.List;

public record ReportContract(
        String name,
        List<String> requiredPoints,
        List<String> requiredEvidenceKeys,
        int minEvidenceCount,
        float minSupportRatio,
        float minCoverage,
        float minConsistency
) {

    public static final String CONTEXT_KEY = "loom.reportContract";

    public ReportContract {
        name = name == null || name.isBlank() ? "default" : name;
        requiredPoints = requiredPoints == null ? List.of() : List.copyOf(requiredPoints);
        requiredEvidenceKeys = requiredEvidenceKeys == null ? List.of() : List.copyOf(requiredEvidenceKeys);
        minEvidenceCount = Math.max(0, minEvidenceCount);
        minSupportRatio = clamp(minSupportRatio);
        minCoverage = clamp(minCoverage);
        minConsistency = clamp(minConsistency);
    }

    public static ReportContract defaults() {
        return new ReportContract(
                "default",
                List.of(),
                List.of(),
                1,
                0.5F,
                0.6F,
                0.8F
        );
    }

    private static float clamp(float value) {
        if (Float.isNaN(value)) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
