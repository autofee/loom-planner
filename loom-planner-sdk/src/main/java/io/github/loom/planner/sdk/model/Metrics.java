package io.github.loom.planner.sdk.model;

public record Metrics(
        float completion,
        float deviation,
        float totalCost,
        int failureCount,
        int loopCount
) {

    public static Metrics empty() {
        return new Metrics(0.0F, 0.0F, 0.0F, 0, 0);
    }

    public Metrics withCompletion(float delta) {
        return new Metrics(clamp(completion + delta), deviation, totalCost, failureCount, loopCount);
    }

    public Metrics withDeviation(float delta) {
        return new Metrics(completion, Math.max(0.0F, deviation + delta), totalCost, failureCount, loopCount);
    }

    public Metrics withCost(float delta) {
        return new Metrics(completion, deviation, Math.max(0.0F, totalCost + delta), failureCount, loopCount);
    }

    public Metrics withFailure() {
        return new Metrics(completion, deviation, totalCost, failureCount + 1, loopCount);
    }

    public Metrics nextLoop() {
        return new Metrics(completion, deviation, totalCost, failureCount, loopCount + 1);
    }

    public boolean complete() {
        return completion >= 1.0F;
    }

    private static float clamp(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
