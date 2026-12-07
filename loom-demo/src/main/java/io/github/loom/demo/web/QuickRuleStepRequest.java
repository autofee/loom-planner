package io.github.loom.demo.web;

public record QuickRuleStepRequest(
        String goal,
        String step,
        String period,
        Integer topK,
        boolean skipCognitionSetup
) {
}
