package io.github.loom.planner.sdk.model.context;

import io.github.loom.planner.sdk.model.Metrics;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

public final class ContextLedger {

    public static final String CONTEXT_KEY = "loom.contextLedger";

    private static final String FLAG_KEY_PREFIX = "plan.flag.";
    private static final String PLAN_RECORD_PREFIX = "plan.event.";
    private static final String FAILURE_HISTORY_KEY = "runtime.failureHistory";
    private static final String RECENT_OUTPUTS_KEY = "runtime.recentOutputs";

    private final List<ContextEntry> entries = new CopyOnWriteArrayList<>();

    public ContextEntry put(
            ContextLayer layer,
            String key,
            Object content,
            String source,
            float confidence,
            Set<String> tags,
            List<String> evidenceIds
    ) {
        ContextEntry entry = new ContextEntry(
                UUID.randomUUID().toString(),
                layer,
                key,
                String.valueOf(content),
                source,
                confidence,
                tags,
                evidenceIds,
                Instant.now()
        );
        entries.removeIf(existing -> existing.layer() == layer && existing.key().equals(key));
        entries.add(entry);
        return entry;
    }

    public ContextEntry recordInteraction(String key, Object content, String source) {
        return put(ContextLayer.INTERACTION, key, content, source, 1.0F, Set.of("interaction"), List.of());
    }

    public ContextEntry recordIntent(String key, Object content, String source) {
        return put(ContextLayer.INTENT, key, content, source, 0.95F, Set.of("intent", "delivery"), List.of());
    }

    public ContextEntry recordCognition(String key, Object content, String source) {
        return put(ContextLayer.COGNITION, key, content, source, 0.85F, Set.of("cognition"), List.of());
    }

    public ContextEntry recordPlanning(String key, Object content, String source) {
        return put(ContextLayer.PLANNING, key, content, source, 0.8F, Set.of("planning"), List.of());
    }

    public ContextEntry recordExecution(String key, Object content, String source, boolean success) {
        Set<String> tags = new LinkedHashSet<>();
        tags.add("execution");
        tags.add(success ? "success" : "failure");
        return put(ContextLayer.EXECUTION, key, content, source, success ? 0.9F : 0.5F, tags, List.of());
    }

    public ContextEntry recordResource(
            String key,
            Object content,
            String source,
            float confidence,
            List<String> evidenceIds
    ) {
        Set<String> tags = new LinkedHashSet<>();
        tags.add("resource");
        tags.add("evidence");
        return put(ContextLayer.RESOURCE, key, content, source, confidence, tags, evidenceIds);
    }

    public ContextEntry recordPlanEvent(
            String planId,
            int depth,
            String action,
            String detail,
            Metrics metrics
    ) {
        Set<String> tags = new LinkedHashSet<>();
        tags.add("plan-record");
        tags.add("plan:" + planId);
        tags.add("depth:" + depth);
        tags.add("action:" + action);
        ContextEntry entry = new ContextEntry(
                UUID.randomUUID().toString(),
                ContextLayer.PLANNING,
                PLAN_RECORD_PREFIX + planId + "." + planRecords(planId).size(),
                detail,
                "Plan.record",
                1.0F,
                tags,
                List.of(),
                Instant.now(),
                metrics == null ? Metrics.empty() : metrics
        );
        entries.add(entry);
        return entry;
    }

    public List<ContextEntry> planRecords(String planId) {
        List<ContextEntry> result = new ArrayList<>();
        for (ContextEntry entry : entries) {
            if (entry.layer() == ContextLayer.PLANNING
                    && entry.key().startsWith(PLAN_RECORD_PREFIX)
                    && entry.tags().contains("plan:" + planId)) {
                result.add(entry);
            }
        }
        return List.copyOf(result);
    }

    public void setFlag(String planId, String flag, boolean value) {
        put(
                ContextLayer.PLANNING,
                FLAG_KEY_PREFIX + planId + "." + flag,
                Boolean.toString(value),
                "PlanFlag",
                1.0F,
                Set.of("flag", "plan:" + planId, flag),
                List.of()
        );
    }

    public boolean isFlag(String planId, String flag) {
        ContextEntry entry = find(ContextLayer.PLANNING, FLAG_KEY_PREFIX + planId + "." + flag);
        return entry != null && Boolean.parseBoolean(entry.content());
    }

    public boolean clearFlag(String planId, String flag) {
        String key = FLAG_KEY_PREFIX + planId + "." + flag;
        boolean removed = entries.removeIf(entry -> entry.layer() == ContextLayer.PLANNING
                && entry.key().equals(key));
        return removed;
    }

    public List<String> failureHistory() {
        return values(FAILURE_HISTORY_KEY);
    }

    public void addFailure(String error) {
        if (error == null || error.isBlank()) {
            return;
        }
        List<String> failures = new ArrayList<>(failureHistory());
        failures.add(error);
        while (failures.size() > 5) {
            failures.remove(0);
        }
        put(
                ContextLayer.EXECUTION,
                FAILURE_HISTORY_KEY,
                join(failures),
                "PlanRuntime",
                1.0F,
                Set.of("runtime", "failure-history"),
                List.of()
        );
    }

    public List<String> recentOutputs() {
        return values(RECENT_OUTPUTS_KEY);
    }

    public void addRecentOutput(Object output) {
        if (output == null) {
            return;
        }
        List<String> outputs = new ArrayList<>(recentOutputs());
        outputs.add(String.valueOf(output));
        while (outputs.size() > 3) {
            outputs.remove(0);
        }
        put(
                ContextLayer.EXECUTION,
                RECENT_OUTPUTS_KEY,
                join(outputs),
                "PlanRuntime",
                1.0F,
                Set.of("runtime", "recent-outputs"),
                List.of()
        );
    }

    public List<ContextEntry> all() {
        return List.copyOf(entries);
    }

    public List<ContextEntry> byLayer(ContextLayer layer) {
        List<ContextEntry> result = new ArrayList<>();
        for (ContextEntry entry : entries) {
            if (entry.layer() == layer) {
                result.add(entry);
            }
        }
        return List.copyOf(result);
    }

    public ContextEntry find(ContextLayer layer, String key) {
        for (ContextEntry entry : entries) {
            if (entry.layer() == layer && entry.key().equals(key)) {
                return entry;
            }
        }
        return null;
    }

    public Map<ContextLayer, Integer> summary() {
        Map<ContextLayer, Integer> summary = new LinkedHashMap<>();
        for (ContextLayer layer : ContextLayer.values()) {
            summary.put(layer, 0);
        }
        for (ContextEntry entry : entries) {
            summary.put(entry.layer(), summary.get(entry.layer()) + 1);
        }
        return Map.copyOf(summary);
    }

    public int size() {
        return entries.size();
    }

    public static ContextLedger getOrCreate(Map<String, Object> context) {
        if (context == null) {
            return new ContextLedger();
        }
        Object raw = context.get(CONTEXT_KEY);
        if (raw instanceof ContextLedger ledger) {
            return ledger;
        }
        ContextLedger created = new ContextLedger();
        context.put(CONTEXT_KEY, created);
        return created;
    }

    public static ContextLedger from(Map<String, Object> context) {
        if (context != null && context.get(CONTEXT_KEY) instanceof ContextLedger ledger) {
            return ledger;
        }
        return new ContextLedger();
    }

    private List<String> values(String key) {
        ContextEntry entry = find(ContextLayer.EXECUTION, key);
        if (entry == null || entry.content().isBlank()) {
            return List.of();
        }
        return List.of(entry.content().split("\\n", -1));
    }

    private String join(List<String> values) {
        return String.join("\n", values);
    }
}
