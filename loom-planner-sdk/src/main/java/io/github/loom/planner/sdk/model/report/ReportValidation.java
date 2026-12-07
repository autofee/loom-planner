package io.github.loom.planner.sdk.model.report;

import java.util.List;

public record ReportValidation(
        boolean passed,
        float score,
        float supportRatio,
        float coverage,
        float consistency,
        int evidenceCount,
        int claimCount,
        int unsupportedClaimCount,
        List<String> issues,
        List<Claim> claims,
        List<Evidence> evidence
) {

    public ReportValidation {
        issues = issues == null ? List.of() : List.copyOf(issues);
        claims = claims == null ? List.of() : List.copyOf(claims);
        evidence = evidence == null ? List.of() : List.copyOf(evidence);
    }

    public static ReportValidation notEvaluated() {
        return new ReportValidation(
                false,
                0.0F,
                0.0F,
                0.0F,
                1.0F,
                0,
                0,
                0,
                List.of("报告检验未执行"),
                List.of(),
                List.of()
        );
    }
}
