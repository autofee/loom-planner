package io.github.loom.planner.core.planner.template;

import io.github.loom.planner.sdk.api.PlanTemplate;
import io.github.loom.planner.sdk.api.Planner;
import io.github.loom.planner.sdk.api.Propeller;
import io.github.loom.planner.sdk.api.ToolRegistry;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.context.ContextLedger;
import io.github.loom.planner.sdk.model.PlanComposition;
import io.github.loom.planner.sdk.model.PlanRequest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class DefaultPlanTemplate<C> implements PlanTemplate<C> {

    public record Node(
            String name,
            String goal,
            Map<String, Object> inputs,
            List<Node> children,
            List<Node> alternatives
    ) {
        public Node {
            goal = goal == null || goal.isBlank() ? name : goal;
            inputs = inputs == null ? Map.of() : Map.copyOf(inputs);
            children = children == null ? List.of() : List.copyOf(children);
            alternatives = alternatives == null ? List.of() : List.copyOf(alternatives);
        }

        public static Node of(String name) {
            return of(name, name);
        }

        public static Node of(String name, String goal) {
            return new Node(name, goal, Map.of(), List.of(), List.of());
        }

        public Node withInput(String key, Object value) {
            Map<String, Object> next = new LinkedHashMap<>(inputs);
            next.put(key, value);
            return new Node(name, goal, next, children, alternatives);
        }

        public Node withChild(Node child) {
            List<Node> next = new ArrayList<>(children);
            next.add(child);
            return new Node(name, goal, inputs, next, alternatives);
        }

        public Node withoutChild(String childName) {
            List<Node> next = new ArrayList<>(children);
            next.removeIf(node -> node.name().equals(childName));
            return new Node(name, goal, inputs, next, alternatives);
        }

        public Node withAlternative(Node alternative) {
            List<Node> next = new ArrayList<>(alternatives);
            next.add(alternative);
            return new Node(name, goal, inputs, children, next);
        }

        public Node withoutAlternative(String alternativeName) {
            List<Node> next = new ArrayList<>(alternatives);
            next.removeIf(node -> node.name().equals(alternativeName));
            return new Node(name, goal, inputs, children, next);
        }
    }

    private final String id;
    private final String name;
    private final String strategy;
    private final int priority;
    private final Set<String> keywords;
    private final List<Node> sequence;
    private final List<Node> alternatives;
    private final Propeller<C> terminalPropeller;

    public DefaultPlanTemplate(
            String id,
            String name,
            String strategy,
            int priority,
            Set<String> keywords,
            List<Node> sequence,
            List<Node> alternatives,
            Propeller<C> terminalPropeller
    ) {
        this.id = id;
        this.name = name;
        this.strategy = strategy;
        this.priority = priority;
        this.keywords = keywords == null ? Set.of() : Set.copyOf(keywords);
        this.sequence = sequence == null ? List.of() : List.copyOf(sequence);
        this.alternatives = alternatives == null ? List.of() : List.copyOf(alternatives);
        this.terminalPropeller = terminalPropeller;
    }

    public static DefaultPlanTemplate<Map<String, Object>> swot() {
        return new DefaultPlanTemplate<>(
                "strategy.swot",
                "SWOT 分析模板",
                "SWOT",
                100,
                Set.of("swot", "竞争力", "竞争分析", "分析产品竞争力"),
                List.of(
                        Node.of("优势分析", "分析产品的内部优势"),
                        Node.of("劣势分析", "分析产品的内部劣势"),
                        Node.of("机会分析", "分析外部市场机会"),
                        Node.of("威胁分析", "分析外部竞争威胁")
                ),
                List.of(Node.of("简版竞争力分析", "用简化维度快速分析产品竞争力")),
                null
        );
    }

    public String id() { return id; }
    public String strategy() { return strategy; }
    public Set<String> keywords() { return keywords; }
    public List<Node> sequence() { return sequence; }
    public List<Node> alternatives() { return alternatives; }
    public Propeller<C> terminalPropeller() { return terminalPropeller; }

    @Override
    public String name() {
        return name;
    }

    @Override
    public int priority() {
        return priority;
    }

    @Override
    public boolean matches(Plan<C> plan) {
        if (plan == null) {
            return false;
        }
        String text = (plan.name() + " " + plan.request().masterGoal()).toLowerCase(Locale.ROOT);
        return keywords.stream()
                .map(keyword -> keyword.toLowerCase(Locale.ROOT))
                .anyMatch(text::contains);
    }

    @Override
    public Plan<C> build(Plan<C> plan, ToolRegistry<C> toolRegistry) {
        PlanRequest request = PlanRequest.of(
                name,
                plan.request().inputs(),
                plan.depth() + 1,
                plan.request().topK()
        );

        if (terminalPropeller != null) {
            Plan<C> terminal = Plan.determined(
                    name,
                    request,
                    plan.planner(),
                    plan.context(),
                    terminalPropeller,
                    plan.parentPlan(),
                    plan.initPolicy()
            );
            markTemplate(terminal);
            return terminal;
        }

        Plan<C> composite = Plan.composite(
                name,
                request,
                plan.planner(),
                plan.context(),
                plan.parentPlan(),
                plan.initPolicy(),
                PlanComposition.SEQUENCE,
                List.of()
        );
        for (Node node : sequence) {
            composite.addSubPlan(nodePlan(composite, node));
        }
        for (Node alternative : alternatives) {
            composite.addPendingPlan(nodePlan(composite, alternative));
        }
        composite.setConfidence(0.9F);
        composite.setEstimatedCost(composite.subPlans().size() * 2.0F);
        markTemplate(composite);
        return composite;
    }

    public DefaultPlanTemplate<C> withSequenceChild(Node child) {
        List<Node> next = new ArrayList<>(sequence);
        next.add(child);
        return new DefaultPlanTemplate<>(
                id, name, strategy, priority, keywords, next, alternatives, terminalPropeller
        );
    }

    public DefaultPlanTemplate<C> withoutSequenceChild(String childName) {
        List<Node> next = new ArrayList<>(sequence);
        next.removeIf(node -> node.name().equals(childName));
        return new DefaultPlanTemplate<>(
                id, name, strategy, priority, keywords, next, alternatives, terminalPropeller
        );
    }

    public DefaultPlanTemplate<C> withAlternative(Node alternative) {
        List<Node> next = new ArrayList<>(alternatives);
        next.add(alternative);
        return new DefaultPlanTemplate<>(
                id, name, strategy, priority, keywords, sequence, next, terminalPropeller
        );
    }

    public DefaultPlanTemplate<C> withoutAlternative(String alternativeName) {
        List<Node> next = new ArrayList<>(alternatives);
        next.removeIf(node -> node.name().equals(alternativeName));
        return new DefaultPlanTemplate<>(
                id, name, strategy, priority, keywords, sequence, next, terminalPropeller
        );
    }

    public DefaultPlanTemplate<C> withKeyword(String keyword) {
        Set<String> next = new LinkedHashSet<>(keywords);
        next.add(keyword);
        return new DefaultPlanTemplate<>(
                id, name, strategy, priority, next, sequence, alternatives, terminalPropeller
        );
    }

    public DefaultPlanTemplate<C> withTerminalPropeller(Propeller<C> propeller) {
        return new DefaultPlanTemplate<>(
                id, name, strategy, priority, keywords, sequence, alternatives, propeller
        );
    }

    private Plan<C> nodePlan(Plan<C> parent, Node node) {
        Map<String, Object> inputs = new LinkedHashMap<>(parent.request().inputs());
        inputs.putAll(node.inputs());
        PlanRequest request = PlanRequest.of(
                node.goal(),
                inputs,
                parent.depth() + 1,
                parent.request().topK()
        );
        Plan<C> plan = Plan.undetermined(
                node.name(),
                request,
                parent.planner(),
                parent.context(),
                parent,
                parent.initPolicy()
        );
        if (!node.children().isEmpty()) {
            plan.setComposition(PlanComposition.SEQUENCE);
            for (Node child : node.children()) {
                plan.addSubPlan(nodePlan(plan, child));
            }
        }
        for (Node alternative : node.alternatives()) {
            plan.addPendingPlan(nodePlan(plan, alternative));
        }
        plan.setConfidence(0.8F);
        plan.setEstimatedCost(1.0F);
        return plan;
    }

    @SuppressWarnings("unchecked")
    private void markTemplate(Plan<C> plan) {
        if (plan.context() instanceof Map<?, ?> map) {
            ContextLedger.getOrCreate((Map<String, Object>) map)
                    .setFlag(plan.id(), "templateExpanded", true);
        }
    }
}
