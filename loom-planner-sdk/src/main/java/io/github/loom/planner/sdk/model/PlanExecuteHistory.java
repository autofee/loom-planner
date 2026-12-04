package io.github.loom.planner.sdk.model;

import java.util.ArrayList;
import java.util.List;

public final class PlanExecuteHistory<C> {

    private final List<PlanExecutionRecord<C>> records = new ArrayList<>();

    public void add(PlanExecutionRecord<C> record) {
        records.add(record);
    }

    public List<PlanExecutionRecord<C>> all() {
        return List.copyOf(records);
    }

    public int size() {
        return records.size();
    }

    public PlanExecutionRecord<C> last() {
        return records.isEmpty() ? null : records.get(records.size() - 1);
    }
}
