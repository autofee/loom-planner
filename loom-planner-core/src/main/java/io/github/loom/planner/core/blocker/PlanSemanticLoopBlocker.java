package io.github.loom.planner.core.blocker;

import io.github.loom.planner.sdk.api.PlanBlocker;
import io.github.loom.planner.sdk.model.context.ContextLedger;
import io.github.loom.planner.sdk.decision.PlanBlockerAction;
import io.github.loom.planner.sdk.decision.PlanBlockerDecision;
import io.github.loom.planner.sdk.decision.PlanBlockerSnapshot;

import java.util.List;
import java.util.Map;

public class PlanSemanticLoopBlocker implements PlanBlocker<Map<String, Object>> {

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
        List<String> outputs = ContextLedger.from(context).recentOutputs();
        if (outputs.size() < 3) {
            return PlanBlockerDecision.none();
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
