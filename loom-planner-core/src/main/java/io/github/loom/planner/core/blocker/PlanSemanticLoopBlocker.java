package io.github.loom.planner.core.blocker;

import io.github.loom.planner.sdk.api.PlanBlocker;
import io.github.loom.planner.sdk.decision.PlanBlockerAction;
import io.github.loom.planner.sdk.decision.PlanBlockerDecision;
import io.github.loom.planner.sdk.decision.PlanBlockerSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class PlanSemanticLoopBlocker implements PlanBlocker<Map<String, Object>> {

    public static final String RECENT_OUTPUTS_KEY = "loom.recentOutputs";

    @Override
    public String name() {
        return "PlanSemanticLoopBlocker";
    }

    @Override
    public int priority() {
        return 50;
    }

    @Override
    public PlanBlockerDecision check(
            Map<String, Object> context,
            PlanBlockerSnapshot<Map<String, Object>> snapshot
    ) {
        Object raw = context.get(RECENT_OUTPUTS_KEY);
        if (!(raw instanceof List<?> list) || list.size() < 3) {
            return PlanBlockerDecision.none();
        }
        List<String> outputs = new ArrayList<>();
        for (Object item : list) {
            outputs.add(String.valueOf(item));
        }
        String last = outputs.get(outputs.size() - 1);
        if (last.equals(outputs.get(outputs.size() - 2)) && last.equals(outputs.get(outputs.size() - 3))) {
            return PlanBlockerDecision.of(
                    PlanBlockerAction.STOP_PLAN,
                    "最近三次输出相同，判定为语义打转"
            );
        }
        return PlanBlockerDecision.none();
    }
}
