package io.github.loom.demo.web;

import io.github.loom.graph.model.GraphDefinition;
import io.github.loom.planner.core.planner.template.DefaultPlanTemplate;
import io.github.loom.planner.core.planner.template.GraphPlanTemplate;
import io.github.loom.planner.core.support.PropellerBuilderRegistry;
import io.github.loom.planner.sdk.api.PlanTemplate;
import io.github.loom.planner.sdk.api.PlanTemplateRegistry;
import io.github.loom.planner.sdk.api.PropellerBuilder;
import io.github.loom.planner.sdk.api.PropellerBuilderProvider;
import io.github.loom.planner.sdk.api.PropellerBuilderProviderRegistry;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.api.ToolRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class ComponentCatalog {

    private final ToolRegistry<Map<String, Object>> toolRegistry;
    private final PropellerBuilderRegistry<Map<String, Object>> builderRegistry;
    private final PropellerBuilderProviderRegistry<Map<String, Object>> builderProviderRegistry;
    private final PlanTemplateRegistry<Map<String, Object>> templateRegistry;
    private final ObjectProvider<GraphDefinition> graphDefinitions;

    public ComponentCatalog(
            ToolRegistry<Map<String, Object>> toolRegistry,
            PropellerBuilderRegistry<Map<String, Object>> builderRegistry,
            PropellerBuilderProviderRegistry<Map<String, Object>> builderProviderRegistry,
            PlanTemplateRegistry<Map<String, Object>> templateRegistry,
            ObjectProvider<GraphDefinition> graphDefinitions
    ) {
        this.toolRegistry = toolRegistry;
        this.builderRegistry = builderRegistry;
        this.builderProviderRegistry = builderProviderRegistry;
        this.templateRegistry = templateRegistry;
        this.graphDefinitions = graphDefinitions;
    }

    public Map<String, Object> summary() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tools", tools().size());
        result.put("propellerBuilders", builders().size());
        result.put("propellerBuilderProviders", builderProviders().size());
        result.put("planTemplates", templates().size());
        result.put("graphDefinitions", graphs().size());
        return result;
    }

    public List<Map<String, Object>> tools() {
        List<Map<String, Object>> items = new ArrayList<>();
        for (Tool<Map<String, Object>> tool : toolRegistry.all()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", tool.name());
            item.put("entity", tool.entity());
            item.put("input", tool.input());
            item.put("output", tool.output());
            item.put("priority", tool.priority());
            item.put("tags", join(tool.tags()));
            item.put("capabilities", join(tool.capabilities()));
            item.put("interactionMode", String.valueOf(tool.interactionMode()));
            items.add(item);
        }
        return items;
    }

    public List<Map<String, Object>> builders() {
        List<Map<String, Object>> items = new ArrayList<>();
        for (PropellerBuilder<Map<String, Object>> builder : builderRegistry.all()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", builder.name());
            item.put("entity", builder.entity());
            item.put("input", builder.input());
            item.put("output", builder.output());
            item.put("priority", builder.priority());
            items.add(item);
        }
        return items;
    }

    public List<Map<String, Object>> builderProviders() {
        List<Map<String, Object>> items = new ArrayList<>();
        for (PropellerBuilderProvider<Map<String, Object>> provider : builderProviderRegistry.all()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", provider.name());
            item.put("priority", provider.priority());
            item.put("builders", join(provider.getBuilders().stream()
                    .map(PropellerBuilder::name)
                    .collect(java.util.stream.Collectors.toSet())));
            items.add(item);
        }
        return items;
    }

    public List<Map<String, Object>> templates() {
        List<Map<String, Object>> items = new ArrayList<>();
        for (PlanTemplate<Map<String, Object>> template : templateRegistry.all()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", template.name());
            item.put("priority", template.priority());
            if (template instanceof DefaultPlanTemplate<Map<String, Object>> defaultTemplate) {
                item.put("id", defaultTemplate.id());
                item.put("strategy", defaultTemplate.strategy());
                item.put("keywords", join(defaultTemplate.keywords()));
                item.put("sequence", join(defaultTemplate.sequence().stream()
                        .map(DefaultPlanTemplate.Node::name)
                        .collect(java.util.stream.Collectors.toSet())));
                item.put("alternatives", join(defaultTemplate.alternatives().stream()
                        .map(DefaultPlanTemplate.Node::name)
                        .collect(java.util.stream.Collectors.toSet())));
                item.put("terminalPropeller", defaultTemplate.terminalPropeller() == null
                        ? "-"
                        : defaultTemplate.terminalPropeller().name());
            } else if (template instanceof GraphPlanTemplate<?> graphTemplate) {
                GraphDefinition definition = graphTemplate.definition();
                item.put("id", definition.id());
                item.put("strategy", definition.source());
                item.put("keywords", join(definition.goalPatterns()));
                item.put("sequence", definition.nodes().stream()
                        .map(GraphDefinition.Node::id)
                        .collect(java.util.stream.Collectors.toSet()));
                item.put("alternatives", "-");
                item.put("terminalPropeller", graphTemplate.projection().name());
            }
            items.add(item);
        }
        return items;
    }

    public List<Map<String, Object>> graphs() {
        List<Map<String, Object>> items = new ArrayList<>();
        graphDefinitions.orderedStream().forEach(definition -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", definition.id());
            item.put("name", definition.name());
            item.put("entity", definition.entity());
            item.put("input", definition.input());
            item.put("output", definition.output());
            item.put("version", definition.version());
            item.put("source", definition.source());
            item.put("priority", definition.priority());
            item.put("confidence", definition.confidence());
            item.put("goalPatterns", join(definition.goalPatterns()));
            item.put("nodes", definition.nodes().stream()
                    .map(GraphDefinition.Node::id)
                    .collect(java.util.stream.Collectors.toSet()));
            item.put("edges", definition.edges().stream()
                    .map(edge -> edge.from() + "->" + edge.to())
                    .collect(java.util.stream.Collectors.toSet()));
            items.add(item);
        });
        return items;
    }

    private String join(Set<String> values) {
        return values == null || values.isEmpty() ? "-" : String.join(", ", values);
    }
}
