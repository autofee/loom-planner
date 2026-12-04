package io.github.loom.planner.sdk.model;

public record PlanResult<C>(
        boolean success,
        String terminalReason,
        Metrics metrics,
        Object output,
        Plan<C> plan,
        StepResult stepResult
) {

    public static <C> PlanResult<C> of(
            boolean success,
            String terminalReason,
            Metrics metrics,
            Object output,
            Plan<C> plan,
            StepResult stepResult
    ) {
        return new PlanResult<>(success, terminalReason, metrics, output, plan, stepResult);
    }
}
