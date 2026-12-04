package io.github.loom.planner.core.support;

import io.github.loom.planner.sdk.api.Propeller;
import io.github.loom.planner.sdk.api.PropellerBuilder;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.api.ToolRegistry;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PropellerBuildResult;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class PropellerFactory<C> {

    private final PropellerBuilderRegistry<C> builderRegistry;
    private final ToolRegistry<C> toolRegistry;

    public PropellerFactory(
            PropellerBuilderRegistry<C> builderRegistry,
            ToolRegistry<C> toolRegistry
    ) {
        this.builderRegistry = builderRegistry;
        this.toolRegistry = toolRegistry;
    }

    public ToolRegistry<C> toolRegistry() {
        return toolRegistry;
    }

    public PropellerBuildResult<C> generateByPlan(Plan<C> plan) {
        PropellerBuilder<C> builder = builderRegistry.findMatching(plan);
        if (builder != null) {
            Propeller<C> propeller = builder.build(plan, toolRegistry);
            if (propeller != null) {
                return PropellerBuildResult.built(propeller, "BUILDER:" + builder.name());
            }
        }

        List<Tool<C>> tools = toolRegistry.resolve(plan);
        if (!tools.isEmpty()) {
            return PropellerBuildResult.built(defaultPropeller(plan, tools), "TOOL_REGISTRY");
        }

        return PropellerBuildResult.notBuildable(
                "没有匹配的 PropellerBuilder，且 ToolRegistry 中未找到相关工具"
        );
    }

    private Propeller<C> defaultPropeller(Plan<C> plan, List<Tool<C>> tools) {
        List<Tool<C>> pendingTools = List.copyOf(tools);
        Set<String> tags = new LinkedHashSet<>();
        for (Tool<C> tool : tools) {
            tags.addAll(tool.tags());
            tags.addAll(tool.capabilities());
        }
        return new Propeller<>() {
            @Override public String name() { return "auto-" + plan.name(); }
            @Override public String goal() { return plan.name(); }
            @Override public Set<String> tags() { return tags; }
            @Override public List<Tool<C>> pendingTools() { return pendingTools; }
            @Override public float progressWeight() { return 1.0F; }
            @Override public int priority() { return 0; }
        };
    }
}
