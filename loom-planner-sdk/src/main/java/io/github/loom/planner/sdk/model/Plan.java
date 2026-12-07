package io.github.loom.planner.sdk.model;

import io.github.loom.planner.sdk.api.Planner;
import io.github.loom.planner.sdk.api.Propeller;
import io.github.loom.planner.sdk.model.context.ContextEntry;
import io.github.loom.planner.sdk.model.context.ContextLedger;
import io.github.loom.planner.sdk.model.intent.Deliverable;
import io.github.loom.planner.sdk.model.intent.Intent;
import io.github.loom.planner.sdk.model.intent.IntentKind;
import io.github.loom.planner.sdk.model.intent.IntentSet;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class Plan<C> {

    public record SubPlansMode(
            Dependency dependency,
            Schedule schedule,
            FailurePolicy failurePolicy
    ) {

        public enum Dependency {
            STRICT_SEQUENCE,
            INDEPENDENT
        }

        public enum Schedule {
            SEQUENTIAL,
            PARALLEL
        }

        public enum FailurePolicy {
            CANCEL_REST,
            CONTINUE_ALL,
            BEST_EFFORT
        }

        public static final SubPlansMode STRICT_SEQUENCE = strictSequence();
        public static final SubPlansMode SERIAL_INDEPENDENT = serialIndependent();
        public static final SubPlansMode PARALLEL_INDEPENDENT = parallelIndependent();

        @Deprecated
        public static final SubPlansMode SEQUENCE = STRICT_SEQUENCE;

        @Deprecated
        public static final SubPlansMode PARALLEL = PARALLEL_INDEPENDENT;

        public SubPlansMode {
            dependency = dependency == null ? Dependency.INDEPENDENT : dependency;
            schedule = schedule == null ? Schedule.SEQUENTIAL : schedule;
            failurePolicy = failurePolicy == null ? FailurePolicy.CANCEL_REST : failurePolicy;
        }

        public static SubPlansMode of(
                Dependency dependency,
                Schedule schedule,
                FailurePolicy failurePolicy
        ) {
            return new SubPlansMode(dependency, schedule, failurePolicy);
        }

        public static SubPlansMode strictSequence() {
            return new SubPlansMode(
                    Dependency.STRICT_SEQUENCE,
                    Schedule.SEQUENTIAL,
                    FailurePolicy.CANCEL_REST
            );
        }

        public static SubPlansMode serialIndependent() {
            return new SubPlansMode(
                    Dependency.INDEPENDENT,
                    Schedule.SEQUENTIAL,
                    FailurePolicy.CONTINUE_ALL
            );
        }

        public static SubPlansMode parallelIndependent() {
            return new SubPlansMode(
                    Dependency.INDEPENDENT,
                    Schedule.PARALLEL,
                    FailurePolicy.CONTINUE_ALL
            );
        }

        public static SubPlansMode parallelBestEffort() {
            return new SubPlansMode(
                    Dependency.INDEPENDENT,
                    Schedule.PARALLEL,
                    FailurePolicy.BEST_EFFORT
            );
        }

        public boolean isParallel() {
            return schedule == Schedule.PARALLEL;
        }

        public boolean cancelRestOnFailure() {
            return failurePolicy == FailurePolicy.CANCEL_REST;
        }
    }

    private final String id;
    private String name;
    private PlanKind kind;
    private final PlanRequest request;
    private final Planner<C> planner;
    private final C context;
    private final List<Plan<C>> pendingPlans = new ArrayList<>();
    private final List<Plan<C>> subPlans = new ArrayList<>();
    private PlanComposition composition = PlanComposition.ALTERNATIVE;
    private int currentSubPlanIndex;
    private final PlanExecuteHistory<C> history = new PlanExecuteHistory<>();
    private final Map<String, PlanAnchor> anchors = new LinkedHashMap<>();
    private int currentIndex;
    private Propeller<C> propeller;
    private Plan<C> parentPlan;
    private PlanInitPolicy initPolicy = PlanInitPolicy.none();
    private Metrics metrics = Metrics.empty();
    private PlanStatus status = PlanStatus.CREATED;
    private PlanResult<C> result;
    private float confidence = 0.8F;
    private float estimatedCost = 1.0F;
    private Intent metaIntent;
    private final List<Intent> supportIntents = new ArrayList<>();
    private final List<Intent> goalIntents = new ArrayList<>();
    private SubPlansMode subPlansMode = SubPlansMode.strictSequence();

    private Plan(String id, String name, PlanKind kind, PlanRequest request, Planner<C> planner,
                 C context, Propeller<C> propeller, Plan<C> parentPlan, PlanInitPolicy initPolicy) {
        this.id = id == null ? UUID.randomUUID().toString() : id;
        this.name = name;
        this.kind = kind;
        this.request = request;
        this.planner = planner;
        this.context = context;
        this.propeller = propeller;
        this.parentPlan = parentPlan;
        this.initPolicy = initPolicy == null ? PlanInitPolicy.none() : initPolicy;
        this.metaIntent = Intent.reportIntent(
                "meta." + this.id,
                name,
                Deliverable.report(List.of("reportValidation.passed=true"))
        );
    }

    public static <C> Plan<C> undetermined(String name, PlanRequest request, Planner<C> planner,
                                           C context, Plan<C> parentPlan, PlanInitPolicy initPolicy) {
        return new Plan<>(UUID.randomUUID().toString(), name, PlanKind.UNDETERMINED,
                request, planner, context, null, parentPlan, initPolicy);
    }

    public static <C> Plan<C> determined(String name, PlanRequest request, Planner<C> planner,
                                         C context, Propeller<C> propeller, Plan<C> parentPlan,
                                         PlanInitPolicy initPolicy) {
        if (propeller == null) {
            throw new IllegalArgumentException("Determined plan requires a propeller");
        }
        return new Plan<>(UUID.randomUUID().toString(), name, PlanKind.DETERMINED,
                request, planner, context, propeller, parentPlan, initPolicy);
    }

    public static <C> Plan<C> composite(
            String name,
            PlanRequest request,
            Planner<C> planner,
            C context,
            Plan<C> parentPlan,
            PlanInitPolicy initPolicy,
            PlanComposition composition,
            List<Plan<C>> subPlans
    ) {
        Plan<C> plan = new Plan<>(UUID.randomUUID().toString(), name, PlanKind.UNDETERMINED,
                request, planner, context, null, parentPlan, initPolicy);
        plan.composition = composition == null ? PlanComposition.SEQUENCE : composition;
        plan.subPlansMode = SubPlansMode.strictSequence();
        if (subPlans != null) {
            for (Plan<C> child : subPlans) {
                plan.addSubPlan(child);
            }
        }
        return plan;
    }

    public String id() { return id; }
    public String name() { return name; }
    public PlanKind kind() { return kind; }
    public boolean isDetermined() { return kind == PlanKind.DETERMINED || propeller != null; }
    public boolean isUndetermined() { return !isDetermined(); }

    public boolean hasPropeller() { return propeller != null; }

    public boolean hasCandidatePlans() { return !pendingPlans.isEmpty(); }

    public boolean needsCandidatePlans() {
        return isUndetermined() && !hasSubPlans() && !hasCandidatePlans();
    }

    public boolean determineByIntent(Propeller<C> nextPropeller) {
        if (nextPropeller == null) {
            return false;
        }
        determine(nextPropeller);
        return true;
    }

    public void determine(Propeller<C> nextPropeller) {
        if (nextPropeller == null) {
            throw new IllegalArgumentException("Propeller must not be null");
        }
        this.kind = PlanKind.DETERMINED;
        this.propeller = nextPropeller;
        record("PLAN_DETERMINED", nextPropeller.name(), metrics);
    }

    public PlanRequest request() { return request; }
    public Planner<C> planner() { return planner; }
    public C context() { return context; }
    public Propeller<C> propeller() { return propeller; }

    public List<Plan<C>> pendingPlans() { return List.copyOf(pendingPlans); }

    public void addPendingPlan(Plan<C> plan) {
        if (plan != null && plan != this) {
            pendingPlans.add(plan);
        }
    }

    public void removePendingPlan(Plan<C> plan) {
        pendingPlans.remove(plan);
        if (currentIndex >= pendingPlans.size()) {
            currentIndex = Math.max(0, pendingPlans.size() - 1);
        }
    }

    public void replacePendingPlans(List<Plan<C>> plans) {
        pendingPlans.clear();
        if (plans != null) {
            pendingPlans.addAll(plans);
        }
        currentIndex = 0;
    }

    public List<Plan<C>> subPlans() { return List.copyOf(subPlans); }

    public boolean hasSubPlans() { return !subPlans.isEmpty(); }

    public PlanComposition composition() { return composition; }

    public void setComposition(PlanComposition composition) {
        this.composition = composition == null ? PlanComposition.ALTERNATIVE : composition;
    }

    public SubPlansMode subPlansMode() { return subPlansMode; }

    public void setSubPlansMode(SubPlansMode subPlansMode) {
        this.subPlansMode = subPlansMode == null ? SubPlansMode.strictSequence() : subPlansMode;
    }

    public Intent metaIntent() { return metaIntent; }

    public void setMetaIntent(Intent metaIntent) {
        this.metaIntent = metaIntent == null
                ? Intent.reportIntent("meta." + id, name, Deliverable.report(List.of("reportValidation.passed=true")))
                : metaIntent;
    }

    public List<Intent> supportIntents() { return List.copyOf(supportIntents); }

    public void addSupportIntent(Intent intent) {
        if (intent != null && !supportIntents.contains(intent)) {
            supportIntents.add(intent);
        }
    }

    public void replaceSupportIntents(List<Intent> intents) {
        supportIntents.clear();
        if (intents != null) {
            for (Intent intent : intents) {
                addSupportIntent(intent);
            }
        }
    }

    public List<Intent> goalIntents() { return List.copyOf(goalIntents); }

    public void addGoalIntent(Intent intent) {
        if (intent != null && !goalIntents.contains(intent)) {
            goalIntents.add(intent);
        }
    }

    public void replaceGoalIntents(List<Intent> intents) {
        goalIntents.clear();
        if (intents != null) {
            for (Intent intent : intents) {
                addGoalIntent(intent);
            }
        }
    }

    public void applyIntentSet(IntentSet intentSet) {
        if (intentSet == null) {
            return;
        }
        if (intentSet.primary() != null) {
            setMetaIntent(intentSet.primary());
        }
        List<Intent> support = new ArrayList<>();
        List<Intent> goals = new ArrayList<>();
        for (Intent intent : intentSet.intents()) {
            if (intent.isWish() || intent.id().equals(metaIntent.id())) {
                continue;
            }
            if (intent.kind() == IntentKind.CONSTRAINT
                    || intent.kind() == IntentKind.CONTEXT_ACQUISITION
                    || intent.tags().contains("constraint")) {
                support.add(intent);
            } else {
                goals.add(intent);
            }
        }
        replaceSupportIntents(support);
        replaceGoalIntents(goals);
    }

    public void addSubPlan(Plan<C> plan) {
        if (plan == null || plan == this) {
            return;
        }
        plan.setParentPlan(this);
        subPlans.add(plan);
    }

    public void removeSubPlan(Plan<C> plan) {
        subPlans.remove(plan);
        if (currentSubPlanIndex >= subPlans.size()) {
            currentSubPlanIndex = Math.max(0, subPlans.size() - 1);
        }
    }

    public void replaceSubPlans(List<Plan<C>> plans) {
        subPlans.clear();
        currentSubPlanIndex = 0;
        if (plans != null) {
            for (Plan<C> plan : plans) {
                addSubPlan(plan);
            }
        }
    }

    public int currentSubPlanIndex() { return currentSubPlanIndex; }

    public boolean hasCurrentSubPlan() {
        return currentSubPlanIndex >= 0 && currentSubPlanIndex < subPlans.size();
    }

    public Plan<C> currentSubPlan() {
        return hasCurrentSubPlan() ? subPlans.get(currentSubPlanIndex) : null;
    }

    public boolean advanceSubPlan() {
        if (currentSubPlanIndex < subPlans.size() - 1) {
            currentSubPlanIndex++;
            return true;
        }
        currentSubPlanIndex = subPlans.size();
        return false;
    }

    public int currentIndex() { return currentIndex; }

    public boolean hasCurrentPlan() {
        return currentIndex >= 0 && currentIndex < pendingPlans.size();
    }

    public Plan<C> currentPendingPlan() {
        return hasCurrentPlan() ? pendingPlans.get(currentIndex) : null;
    }

    public boolean selectPendingPlan(String planId) {
        for (int i = 0; i < pendingPlans.size(); i++) {
            if (pendingPlans.get(i).id().equals(planId)) {
                currentIndex = i;
                return true;
            }
        }
        return false;
    }

    public boolean advance() {
        if (currentIndex < pendingPlans.size() - 1) {
            currentIndex++;
            return true;
        }
        currentIndex = pendingPlans.size();
        return false;
    }
    public Plan<C> parentPlan() { return parentPlan; }

    public void setParentPlan(Plan<C> parentPlan) { this.parentPlan = parentPlan; }

    public int depth() {
        int depth = 0;
        Plan<C> cursor = parentPlan;
        while (cursor != null) {
            depth++;
            cursor = cursor.parentPlan;
        }
        return depth;
    }

    public float confidence() { return confidence; }
    public void setConfidence(float confidence) { this.confidence = confidence; }
    public float estimatedCost() { return estimatedCost; }
    public void setEstimatedCost(float estimatedCost) { this.estimatedCost = estimatedCost; }

    public PlanExecuteHistory<C> history() {
        if (!(context instanceof Map<?, ?>)) {
            return history;
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> map = (Map<String, Object>) context;
        PlanExecuteHistory<C> view = new PlanExecuteHistory<>();
        for (ContextEntry entry : ContextLedger.from(map).planRecords(id)) {
            view.add(new PlanExecutionRecord<>(
                    entry.createdAt(),
                    id,
                    tagValue(entry, "depth:", 0),
                    tagValue(entry, "action:", ""),
                    entry.content(),
                    entry.metrics() == null ? Metrics.empty() : entry.metrics()
            ));
        }
        return view;
    }

    public void record(String action, String detail, Metrics currentMetrics) {
        Metrics metrics = currentMetrics == null ? Metrics.empty() : currentMetrics;
        if (context instanceof Map<?, ?>) {
            @SuppressWarnings("unchecked")
            Map<String, Object> map = (Map<String, Object>) context;
            ContextLedger.getOrCreate(map).recordPlanEvent(id, depth(), action, detail, metrics);
            return;
        }
        history.add(new PlanExecutionRecord<>(Instant.now(), id, depth(), action, detail, metrics));
    }

    private int tagValue(ContextEntry entry, String prefix, int fallback) {
        for (String tag : entry.tags()) {
            if (tag.startsWith(prefix)) {
                try {
                    return Integer.parseInt(tag.substring(prefix.length()));
                } catch (NumberFormatException ignored) {
                    return fallback;
                }
            }
        }
        return fallback;
    }

    private String tagValue(ContextEntry entry, String prefix, String fallback) {
        for (String tag : entry.tags()) {
            if (tag.startsWith(prefix)) {
                return tag.substring(prefix.length());
            }
        }
        return fallback;
    }

    public Map<String, PlanAnchor> anchors() { return Map.copyOf(anchors); }

    public PlanAnchor markAnchor(String anchorId) {
        PlanAnchor anchor = new PlanAnchor(anchorId, id, depth(), currentIndex, Instant.now());
        anchors.put(anchorId, anchor);
        record("ANCHOR_MARK", anchorId, metrics);
        return anchor;
    }

    public PlanAnchor findAnchor(String anchorId) {
        Plan<C> cursor = this;
        while (cursor != null) {
            PlanAnchor anchor = cursor.anchors.get(anchorId);
            if (anchor != null) { return anchor; }
            cursor = cursor.parentPlan;
        }
        return null;
    }

    public Plan<C> resolvePlanById(String planId) {
        if (planId == null) { return null; }
        Set<Plan<C>> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        Plan<C> found = resolveInTree(planId, this, visited);
        if (found != null) { return found; }
        Plan<C> ancestor = parentPlan;
        while (ancestor != null && !visited.contains(ancestor)) {
            found = resolveInTree(planId, ancestor, visited);
            if (found != null) { return found; }
            ancestor = ancestor.parentPlan;
        }
        return null;
    }

    public Plan<C> switchTo(String planId) {
        Plan<C> target = resolvePlanById(planId);
        if (target == null) { return null; }
        if (target.isUndetermined() && target.pendingPlans().isEmpty()
                && initPolicy.depth() == 0 && initPolicy.count() > 0) {
            target.initializePendingPlans(1, initPolicy.count());
        }
        target.record("SWITCH_PLAN", planId, target.metrics);
        target.status = PlanStatus.SWITCHED;
        return target;
    }

    public Plan<C> rollbackToAnchor(String anchorId) {
        PlanAnchor anchor = findAnchor(anchorId);
        if (anchor == null) { return null; }
        Plan<C> target = resolvePlanById(anchor.planId());
        if (target == null) { return null; }
        int maxIndex = Math.max(target.pendingPlans.size(), target.subPlans.size()) - 1;
        target.currentIndex = Math.max(0, Math.min(anchor.currentIndex(), maxIndex));
        target.currentSubPlanIndex = Math.max(0, Math.min(anchor.currentIndex(), target.subPlans.size() - 1));
        target.record("ANCHOR_ROLLBACK", anchorId, target.metrics);
        return target;
    }

    public PlanInitPolicy initPolicy() { return initPolicy; }

    public void setInitPolicy(PlanInitPolicy initPolicy) {
        this.initPolicy = initPolicy == null ? PlanInitPolicy.none() : initPolicy;
    }

    public void initializePendingPlans(int depth, int count) {
        planner.initializePendingPlans(this, depth, count);
    }

    public List<Plan<C>> expand(int count) { return planner.expand(this, count); }

    public Metrics metrics() { return metrics; }
    public void setMetrics(Metrics metrics) { this.metrics = metrics == null ? Metrics.empty() : metrics; }

    public PlanStatus status() { return status; }
    public void setStatus(PlanStatus status) { this.status = status; }

    public PlanResult<C> result() { return result; }
    public void setResult(PlanResult<C> result) { this.result = result; }

    public void adopt(Plan<C> other) {
        this.name = other.name;
        this.kind = other.kind;
        this.propeller = other.propeller;
        this.parentPlan = other.parentPlan;
        this.initPolicy = other.initPolicy;
        this.confidence = other.confidence;
        this.estimatedCost = other.estimatedCost;
        this.metrics = other.metrics;
        this.status = PlanStatus.CREATED;
        this.result = null;
        this.composition = other.composition;
        this.subPlansMode = other.subPlansMode;
        this.metaIntent = other.metaIntent;
        replaceSupportIntents(other.supportIntents());
        replaceGoalIntents(other.goalIntents());
        this.currentSubPlanIndex = 0;
        replacePendingPlans(other.pendingPlans());
        replaceSubPlans(other.subPlans());
    }

    private Plan<C> resolveInTree(String planId, Plan<C> root, Set<Plan<C>> visited) {
        if (root == null || visited.contains(root)) { return null; }
        visited.add(root);
        if (root.id.equals(planId)) { return root; }
        for (Plan<C> child : root.pendingPlans) {
            Plan<C> found = resolveInTree(planId, child, visited);
            if (found != null) { return found; }
        }
        for (Plan<C> child : root.subPlans) {
            Plan<C> found = resolveInTree(planId, child, visited);
            if (found != null) { return found; }
        }
        return null;
    }
}