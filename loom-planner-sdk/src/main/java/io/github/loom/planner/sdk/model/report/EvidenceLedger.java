package io.github.loom.planner.sdk.model.report;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

public final class EvidenceLedger {

    public static final String CONTEXT_KEY = "loom.evidenceLedger";

    private final List<Evidence> evidence = new CopyOnWriteArrayList<>();

    public void add(Evidence item) {
        if (item != null) {
            evidence.add(item);
        }
    }

    public List<Evidence> all() {
        return List.copyOf(evidence);
    }

    public int size() {
        return evidence.size();
    }

    public void declareConflict(String firstId, String secondId) {
        if (firstId == null || secondId == null) {
            return;
        }
        for (int i = 0; i < evidence.size(); i++) {
            Evidence current = evidence.get(i);
            if (current.id().equals(firstId)) {
                evidence.set(i, current.withConflicts(Set.of(secondId)));
            } else if (current.id().equals(secondId)) {
                evidence.set(i, current.withConflicts(Set.of(firstId)));
            }
        }
    }

    @SuppressWarnings("unchecked")
    public static EvidenceLedger getOrCreate(Map<String, Object> context) {
        if (context == null) {
            return new EvidenceLedger();
        }
        Object raw = context.get(CONTEXT_KEY);
        if (raw instanceof EvidenceLedger ledger) {
            return ledger;
        }
        EvidenceLedger created = new EvidenceLedger();
        context.put(CONTEXT_KEY, created);
        return created;
    }

    @SuppressWarnings("unchecked")
    public static EvidenceLedger from(Map<String, Object> context) {
        if (context != null && context.get(CONTEXT_KEY) instanceof EvidenceLedger ledger) {
            return ledger;
        }
        return new EvidenceLedger();
    }
}
