package io.github.loom.planner.core.autoconfigure;

import io.github.loom.graph.api.CheckpointStore;
import io.github.loom.graph.model.GraphDefinition;
import io.github.loom.graph.store.InMemoryCheckpointStore;
import io.github.loom.planner.core.blocker.PlanConfidenceGuard;
import io.github.loom.planner.core.blocker.PlanErrorLimitBlocker;
import io.github.loom.planner.core.blocker.PlanResourceGuard;
import io.github.loom.planner.core.blocker.PlanSemanticLoopBlocker;
import io.github.loom.planner.core.blocker.PlanTimeoutBlocker;
import io.github.loom.planner.core.blocker.ToolFallbackBlocker;
import io.github.loom.planner.core.blocker.ToolHaltBlocker;
import io.github.loom.planner.core.blocker.ToolRetryBlocker;
import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.core.engine.DefaultLoomEngine;
import io.github.loom.planner.core.engine.EngineCheckpoint;
import io.github.loom.planner.core.engine.LoomTemplate;
import io.github.loom.planner.core.llm.LLMBuilderService;
import io.github.loom.planner.core.llm.LLMClient;
import io.github.loom.planner.core.llm.LLMPlanService;
import io.github.loom.planner.core.llm.LLMPromptLoader;
import io.github.loom.planner.core.llm.LLMTemplateService;
import io.github.loom.planner.core.llm.LLMToolRegistry;
import io.github.loom.planner.core.llm.LLMToolService;
import io.github.loom.planner.core.llm.OpenAiCompatibleLLMClient;
import io.github.loom.planner.core.llm.ToolLLMToolAdapter;
import io.github.loom.planner.core.planner.MainPlanner;
import io.github.loom.planner.core.planner.template.DefaultPlanTemplate;
import io.github.loom.planner.core.planner.template.DefaultPlanTemplateRegistry;
import io.github.loom.planner.core.planner.template.GraphPlanTemplate;
import io.github.loom.planner.core.report.ReportValidator;
import io.github.loom.planner.core.support.ConfidenceScorer;
import io.github.loom.planner.core.support.DefaultPlanBlockerChain;
import io.github.loom.planner.core.support.DefaultPropellerBuilderProviderRegistry;
import io.github.loom.planner.core.support.DefaultToolBlockerChain;
import io.github.loom.planner.core.support.DefaultToolRegistry;
import io.github.loom.planner.core.support.NoOpHumanInteractionGateway;
import io.github.loom.planner.core.support.PropellerBuilderRegistry;
import io.github.loom.planner.core.support.PropellerFactory;
import io.github.loom.planner.core.support.DefaultToolProviderRegistry;
import io.github.loom.planner.core.support.RuleBasedConfidenceScorer;
import io.github.loom.planner.core.tool.GraphTool;
import io.github.loom.planner.sdk.api.HumanInteractionGateway;
import io.github.loom.planner.sdk.api.LoomEngine;
import io.github.loom.planner.sdk.api.PlanBlocker;
import io.github.loom.planner.sdk.api.PlanBlockerChain;
import io.github.loom.planner.sdk.api.PlanTemplate;
import io.github.loom.planner.sdk.api.PlanTemplateRegistry;
import io.github.loom.planner.sdk.api.Planner;
import io.github.loom.planner.sdk.api.PropellerBuilder;
import io.github.loom.planner.sdk.api.PropellerBuilderProvider;
import io.github.loom.planner.sdk.api.PropellerBuilderProviderRegistry;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.api.ToolBlocker;
import io.github.loom.planner.sdk.api.ToolBlockerChain;
import io.github.loom.planner.sdk.api.ToolProvider;
import io.github.loom.planner.sdk.api.ToolProviderRegistry;
import io.github.loom.planner.sdk.api.ToolRegistry;
import io.github.loom.planner.sdk.api.TraceListener;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@AutoConfiguration
@ConditionalOnClass(name = "io.github.loom.planner.sdk.api.LoomEngine")
@EnableConfigurationProperties(LoomProperties.class)
@Import(LoomBuiltinToolsConfiguration.class)
public class LoomAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public ToolRegistry<Map<String, Object>> loomToolRegistry(
            ObjectProvider<Tool> tools,
            ObjectProvider<GraphDefinition> graphDefinitions
    ) {
        DefaultToolRegistry<Map<String, Object>> registry = new DefaultToolRegistry<>();
        tools.orderedStream().forEach(tool -> registerTool(registry, tool));
        graphDefinitions.orderedStream().forEach(definition ->
                registry.register(new GraphTool<>(definition, registry)));
        return registry;
    }

    @Bean
    @ConditionalOnMissingBean
    public ToolProviderRegistry<Map<String, Object>> loomToolProviderRegistry(
            ToolRegistry<Map<String, Object>> toolRegistry,
            ObjectProvider<ToolProvider> providers
    ) {
        ToolProviderRegistry<Map<String, Object>> registry =
                new DefaultToolProviderRegistry<>(toolRegistry);
        providers.orderedStream().forEach(provider -> registerProvider(registry, provider));
        return registry;
    }

    @Bean
    @ConditionalOnMissingBean
    public PropellerBuilderRegistry<Map<String, Object>> loomPropellerBuilderRegistry(
            ObjectProvider<PropellerBuilder> builders
    ) {
        PropellerBuilderRegistry<Map<String, Object>> registry = new PropellerBuilderRegistry<>();
        builders.orderedStream().forEach(builder -> registerBuilder(registry, builder));
        return registry;
    }

    @Bean
    @ConditionalOnMissingBean
    public PropellerBuilderProviderRegistry<Map<String, Object>> loomPropellerBuilderProviderRegistry(
            PropellerBuilderRegistry<Map<String, Object>> builderRegistry,
            ObjectProvider<PropellerBuilderProvider> providers
    ) {
        PropellerBuilderProviderRegistry<Map<String, Object>> registry =
                new DefaultPropellerBuilderProviderRegistry<>(builderRegistry);
        providers.orderedStream().forEach(provider -> registerBuilderProvider(registry, provider));
        return registry;
    }

    @Bean
    @ConditionalOnMissingBean
    public PlanTemplateRegistry<Map<String, Object>> loomPlanTemplateRegistry(
            ObjectProvider<PlanTemplate> templates,
            ObjectProvider<GraphDefinition> graphDefinitions
    ) {
        PlanTemplateRegistry<Map<String, Object>> registry = new DefaultPlanTemplateRegistry<>();
        registry.register(DefaultPlanTemplate.swot());
        templates.orderedStream().forEach(template -> registerTemplate(registry, template));
        graphDefinitions.orderedStream().forEach(definition ->
                registry.register(new GraphPlanTemplate<>(definition)));
        return registry;
    }

    @Bean
    @ConditionalOnMissingBean
    public PropellerFactory<Map<String, Object>> loomPropellerFactory(
            PropellerBuilderRegistry<Map<String, Object>> builderRegistry,
            ToolRegistry<Map<String, Object>> toolRegistry
    ) {
        return new PropellerFactory<>(builderRegistry, toolRegistry);
    }

    @Bean
    @ConditionalOnMissingBean
    public HumanInteractionGateway<Map<String, Object>> loomHumanInteractionGateway() {
        return new NoOpHumanInteractionGateway<>();
    }

    @Bean
    @ConditionalOnMissingBean
    public ConfidenceScorer loomConfidenceScorer() {
        return new RuleBasedConfidenceScorer();
    }

    @Bean
    @ConditionalOnMissingBean
    public LLMPromptLoader loomLlmPromptLoader(LoomProperties properties) {
        return new LLMPromptLoader(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public LLMToolRegistry loomLlmToolRegistry(ToolRegistry<Map<String, Object>> toolRegistry) {
        LLMToolRegistry registry = new LLMToolRegistry();
        toolRegistry.all().forEach(tool -> registry.register(new ToolLLMToolAdapter(tool)));
        return registry;
    }

    @Bean
    @ConditionalOnMissingBean
    public LLMClient loomLlmClient(LoomProperties properties, LLMToolRegistry llmToolRegistry) {
        return new OpenAiCompatibleLLMClient(properties, llmToolRegistry);
    }

    @Bean
    @ConditionalOnMissingBean
    public LLMPlanService loomLlmPlanService(
            LLMClient client,
            LLMPromptLoader prompts,
            ToolRegistry<Map<String, Object>> toolRegistry,
            LoomProperties properties
    ) {
        return new LLMPlanService(client, prompts, toolRegistry, properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public LLMBuilderService loomLlmBuilderService(
            LLMClient client,
            LLMPromptLoader prompts,
            ToolRegistry<Map<String, Object>> toolRegistry
    ) {
        return new LLMBuilderService(client, prompts, toolRegistry);
    }

    @Bean
    @ConditionalOnMissingBean
    public LLMTemplateService loomLlmTemplateService(
            LLMClient client,
            LLMPromptLoader prompts,
            ToolRegistry<Map<String, Object>> toolRegistry
    ) {
        return new LLMTemplateService(client, prompts, toolRegistry);
    }

    @Bean
    @ConditionalOnMissingBean
    public LLMToolService loomLlmToolService(
            LLMClient client,
            LLMPromptLoader prompts,
            LLMToolRegistry llmToolRegistry
    ) {
        return new LLMToolService(client, prompts, llmToolRegistry);
    }

    @Bean
    @ConditionalOnMissingBean
    public Planner<Map<String, Object>> loomPlanner(
            PropellerFactory<Map<String, Object>> propellerFactory,
            ConfidenceScorer scorer,
            LoomProperties properties,
            PlanTemplateRegistry<Map<String, Object>> templateRegistry,
            LLMPlanService llmPlanService
    ) {
        return new MainPlanner(
                propellerFactory,
                scorer,
                properties,
                templateRegistry,
                llmPlanService
        );
    }

    @Bean
    @ConditionalOnMissingBean
    public ReportValidator loomReportValidator() {
        return new ReportValidator();
    }

    @Bean
    @ConditionalOnMissingBean
    public PlanBlockerChain<Map<String, Object>> loomPlanBlockerChain(
            LoomProperties properties,
            ObjectProvider<PlanBlocker> customBlockers
    ) {
        List<PlanBlocker<Map<String, Object>>> blockers = new ArrayList<>();
        addPlanBlocker(blockers, new PlanResourceGuard<>(properties.getMaxCost()));
        addPlanBlocker(blockers, new PlanTimeoutBlocker<>(properties.getMaxElapsedMs()));
        addPlanBlocker(blockers, new PlanConfidenceGuard<>(properties.getMinCandidateConfidence()));
        addPlanBlocker(blockers, new PlanErrorLimitBlocker<>(properties.getMaxFailureCount()));
        addPlanBlocker(blockers, new PlanSemanticLoopBlocker());
        customBlockers.orderedStream().forEach(blocker -> addPlanBlocker(blockers, blocker));
        return new DefaultPlanBlockerChain<>(blockers);
    }

    @Bean
    @ConditionalOnMissingBean
    public ToolBlockerChain<Map<String, Object>> loomToolBlockerChain(
            LoomProperties properties,
            ObjectProvider<ToolBlocker> customBlockers
    ) {
        List<ToolBlocker<Map<String, Object>>> blockers = new ArrayList<>();
        addToolBlocker(blockers, new ToolRetryBlocker<>(properties.getToolMaxAttempts()));
        addToolBlocker(blockers, new ToolFallbackBlocker<>());
        addToolBlocker(blockers, new ToolHaltBlocker<>());
        customBlockers.orderedStream().forEach(blocker -> addToolBlocker(blockers, blocker));
        return new DefaultToolBlockerChain<>(blockers);
    }

    @Bean
    @ConditionalOnMissingBean
    public CheckpointStore<String, EngineCheckpoint> loomCheckpointStore() {
        return new InMemoryCheckpointStore<>();
    }

    @Bean
    @ConditionalOnMissingBean
    public LoomEngine<Map<String, Object>> loomEngine(
            Planner<Map<String, Object>> planner,
            PropellerFactory<Map<String, Object>> propellerFactory,
            PlanBlockerChain<Map<String, Object>> planBlockerChain,
            ToolBlockerChain<Map<String, Object>> toolBlockerChain,
            HumanInteractionGateway<Map<String, Object>> humanGateway,
            CheckpointStore<String, EngineCheckpoint> checkpointStore,
            LoomProperties properties,
            ObjectProvider<TraceListener> listeners,
            ReportValidator reportValidator
    ) {
        return new DefaultLoomEngine(
                planner,
                propellerFactory,
                planBlockerChain,
                toolBlockerChain,
                humanGateway,
                checkpointStore,
                properties,
                listeners.orderedStream().toList(),
                reportValidator
        );
    }

    @Bean
    @ConditionalOnMissingBean
    public LoomTemplate loomTemplate(LoomEngine<Map<String, Object>> engine) {
        return new LoomTemplate(engine);
    }

    @SuppressWarnings("unchecked")
    private void registerTool(ToolRegistry<Map<String, Object>> registry, Tool tool) {
        registry.register((Tool<Map<String, Object>>) tool);
    }

    @SuppressWarnings("unchecked")
    private void registerProvider(ToolProviderRegistry<Map<String, Object>> registry, ToolProvider provider) {
        registry.register((ToolProvider<Map<String, Object>>) provider);
    }

    @SuppressWarnings("unchecked")
    private void registerBuilder(
            PropellerBuilderRegistry<Map<String, Object>> registry,
            PropellerBuilder builder
    ) {
        registry.register((PropellerBuilder<Map<String, Object>>) builder);
    }

    @SuppressWarnings("unchecked")
    private void registerBuilderProvider(
            PropellerBuilderProviderRegistry<Map<String, Object>> registry,
            PropellerBuilderProvider provider
    ) {
        registry.register((PropellerBuilderProvider<Map<String, Object>>) provider);
    }

    @SuppressWarnings("unchecked")
    private void registerTemplate(
            PlanTemplateRegistry<Map<String, Object>> registry,
            PlanTemplate template
    ) {
        registry.register((PlanTemplate<Map<String, Object>>) template);
    }

    @SuppressWarnings("unchecked")
    private void addPlanBlocker(List<PlanBlocker<Map<String, Object>>> list, PlanBlocker blocker) {
        PlanBlocker<Map<String, Object>> casted = (PlanBlocker<Map<String, Object>>) blocker;
        boolean exists = list.stream().anyMatch(item -> item.name().equals(casted.name()));
        if (!exists) {
            list.add(casted);
        }
    }

    @SuppressWarnings("unchecked")
    private void addToolBlocker(List<ToolBlocker<Map<String, Object>>> list, ToolBlocker blocker) {
        ToolBlocker<Map<String, Object>> casted = (ToolBlocker<Map<String, Object>>) blocker;
        boolean exists = list.stream().anyMatch(item -> item.name().equals(casted.name()));
        if (!exists) {
            list.add(casted);
        }
    }
}
