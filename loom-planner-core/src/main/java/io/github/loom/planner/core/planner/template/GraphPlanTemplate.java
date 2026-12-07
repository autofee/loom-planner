package io.github.loom.planner.core.planner.template;

import io.github.loom.graph.model.GraphDefinition;
import io.github.loom.planner.core.tool.GraphTool;
import io.github.loom.planner.sdk.api.PlanTemplate;
import io.github.loom.planner.sdk.api.Propeller;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.api.ToolRegistry;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanComposition;
import io.github.loom.planner.sdk.model.PlanRequest;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class GraphPlanTemplate<C> implements PlanTemplate<C> {

    public enum Projection {
        PLAN_SUBTREE,
        COMPOSITE_TOOL
    }

    private final GraphDefinition definition;
    private final Projection projection;

    public GraphPlanTemplate(GraphDefinition definition) {
        this(definition, Projection.PLAN_SUBTREE);
    }

    public GraphPlanTemplate(GraphDefinition definition, Projection projection) {
        if (definition == null) {
            throw new IllegalArgumentException("GraphDefinition must not be null");
        }
        this.definition = definition;
        this.projection = projection == null ? Projection.PLAN_SUBTREE : projection;
    }

    public GraphDefinition definition() {
        return definition;
    }

    public Projection projection() {
        return projection;
    }

    @Override
    public String name() {
        return definition.name();
    }

    @Override
    public int priority() {
        return definition.priority();
    }

    @Override
    public boolean matches(Plan<C> plan) {
        if (plan == null) {
            return false;
        }
        return definition.matches(plan.name() + " " + plan.request().masterGoal());
    }

    @Override
    public Plan<C> build(Plan<C> plan, ToolRegistry<C> toolRegistry) {
        if (projection == Projection.COMPOSITE_TOOL) {
            return buildCompositeToolPlan(plan, toolRegistry);
        }
        return buildSubtreePlan(plan, toolRegistry);
    }

    private Plan<C> buildCompositeToolPlan(Plan<C> plan, ToolRegistry<C> toolRegistry) {
        PlanRequest request = childRequest(plan, definition.output());
        GraphTool<C> graphTool = new GraphTool<>(definition, toolRegistry);
        Propeller<C> propeller = new Propeller<>() {
            @Override public String name() { return definition.id() + "-propeller"; }
            @Override public String goal() { return definition.output(); }
            @Override public String entity() { return definition.entity(); }
            @Override public String input() { return definition.input(); }
            @Override public String output() { return definition.output(); }
            @Override public Set<String> tags() { return graphTool.tags(); }
            @Override public List<Tool<C>> pendingTools() { return List.of(graphTool); }
            @Override public float progressWeight() { return 1.0F; }
            @Override public int priority() { return definition.priority(); }
        };
        Plan<C> result = Plan.determined(
                definition.name(),
                request,
                plan.planner(),
                plan.context(),
                propeller,
                plan.parentPlan(),
                plan.initPolicy()
        );
        result.setConfidence(definition.confidence());
        result.setEstimatedCost(definition.nodes().size() * 2.0F);
        return mark(result);
    }

    private Plan<C> buildSubtreePlan(Plan<C> plan, ToolRegistry<C> toolRegistry) {
        PlanRequest request = childRequest(plan, definition.name());
        Plan<C> composite = Plan.composite(
                definition.name(),
                request,
                plan.planner(),
                plan.context(),
                plan.parentPlan(),
                plan.initPolicy(),
                PlanComposition.SEQUENCE,
                List.of()
        );
        composite.setConfidence(definition.confidence());
        composite.setEstimatedCost(definition.nodes().size() * 2.0F);
        for (GraphDefinition.Node node : definition.topologicalOrder()) {
            composite.addSubPlan(nodePlan(composite, node, toolRegistry));
        }
        return mark(composite);
    }

    private Plan<C> nodePlan(
            Plan<C> parent,
            GraphDefinition.Node node,
            ToolRegistry<C> toolRegistry
    ) {
        PlanRequest request = childRequest(parent, node.name());
        List<Tool<C>> tools = toolRegistry.findByName(node.toolName());
        if (tools.isEmpty()) {
            Plan<C> undetermined = Plan.undetermined(
                    node.name(),
                    request,
                    parent.planner(),
                    parent.context(),
                    parent,
                    parent.initPolicy()
            );
            undetermined.setConfidence(definition.confidence());
            undetermined.setEstimatedCost(1.0F);
            return undetermined;
        }

        Tool<C> tool = tools.get(0);
        Propeller<C> propeller = new Propeller<>() {
            @Override public String name() { return node.id() + "-propeller"; }
            @Override public String goal() { return node.name(); }
            @Override public String entity() { return node.entity(); }
            @Override public String input() { return definition.input(); }
            @Override public String output() { return definition.output(); }
            @Override public Set<String> tags() { return tool.tags(); }
            @Override public List<Tool<C>> pendingTools() { return List.of(tool); }
            @Override public Map<String, Object> buildToolParams(C context) {
                Map<String, Object> params = new LinkedHashMap<>();
                params.putAll(node.params());
                return params;
            }
            @Override public float progressWeight() { return 1.0F; }
            @Override public int priority() { return node.terminal() ? 10 : 0; }
        };
        Plan<C> determined = Plan.determined(
                node.name(),
                request,
                parent.planner(),
                parent.context(),
                propeller,
                parent,
                parent.initPolicy()
        );
        determined.setConfidence(definition.confidence());
        determined.setEstimatedCost(1.0F);
        return determined;
    }

    private PlanRequest childRequest(Plan<C> parent, String goal) {
        Map<String, Object> inputs = new LinkedHashMap<>(parent.request().inputs());
        inputs.put("graphId", definition.id());
        inputs.put("graphVersion", definition.version());
        return PlanRequest.of(
                goal,
                inputs,
                parent.depth() + 1,
                parent.request().topK()
        );
    }

    @SuppressWarnings("unchecked")
    private Plan<C> mark(Plan<C> plan) {
        if (plan.context() instanceof Map<?, ?> map) {
            ((Map<String, Object>) map).put("loom.graphTemplate." + plan.id(), definition.id());
        }
        plan.record("GRAPH_TEMPLATE", definition.id(), plan.metrics());
        return plan;
    }
}
