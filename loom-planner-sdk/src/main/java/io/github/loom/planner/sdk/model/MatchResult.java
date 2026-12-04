package io.github.loom.planner.sdk.model;

public record MatchResult(float score, String source, String reason) {

    public static MatchResult rule(float score, String reason) {
        return new MatchResult(score, "RULE", reason);
    }

    public static MatchResult semantic(float score, String reason) {
        return new MatchResult(score, "SEMANTIC", reason);
    }

    public static MatchResult model(float score, String reason) {
        return new MatchResult(score, "MODEL", reason);
    }
}
