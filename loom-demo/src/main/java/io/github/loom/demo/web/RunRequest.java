package io.github.loom.demo.web;

public record RunRequest(
        String goal,
        String period,
        Integer topK,
        boolean useFallback,
        String planner
) {
}
