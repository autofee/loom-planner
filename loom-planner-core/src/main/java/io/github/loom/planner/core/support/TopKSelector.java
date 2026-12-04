package io.github.loom.planner.core.support;

import io.github.loom.planner.sdk.model.Plan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class TopKSelector<C> {

    public List<Plan<C>> select(List<Plan<C>> plans, int topK, float minConfidence) {
        List<Plan<C>> result = new ArrayList<>();
        for (Plan<C> plan : plans) {
            if (plan.confidence() >= minConfidence) {
                result.add(plan);
            }
        }
        result.sort(
                Comparator.comparingDouble(Plan<C>::confidence).reversed()
                        .thenComparingDouble(Plan<C>::estimatedCost)
        );
        if (result.size() > topK) {
            return new ArrayList<>(result.subList(0, topK));
        }
        return result;
    }
}
