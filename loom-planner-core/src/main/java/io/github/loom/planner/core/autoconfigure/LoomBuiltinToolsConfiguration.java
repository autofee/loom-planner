package io.github.loom.planner.core.autoconfigure;

import io.github.loom.planner.core.planner.builder.BuiltinPropellerBuilders;
import io.github.loom.planner.core.planner.tool.BuiltinToolProviders;
import io.github.loom.planner.sdk.api.PropellerBuilder;
import io.github.loom.planner.sdk.api.ToolProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

@Configuration(proxyBeanMethods = false)
public class LoomBuiltinToolsConfiguration {

    @Bean @ConditionalOnMissingBean(name = "fileToolProvider")
    public ToolProvider<Map<String, Object>> fileToolProvider() {
        return new BuiltinToolProviders.FileToolProvider();
    }

    @Bean @ConditionalOnMissingBean(name = "directoryToolProvider")
    public ToolProvider<Map<String, Object>> directoryToolProvider() {
        return new BuiltinToolProviders.DirectoryToolProvider();
    }

    @Bean @ConditionalOnMissingBean(name = "searchToolProvider")
    public ToolProvider<Map<String, Object>> searchToolProvider() {
        return new BuiltinToolProviders.SearchToolProvider();
    }

    @Bean @ConditionalOnMissingBean(name = "webToolProvider")
    public ToolProvider<Map<String, Object>> webToolProvider() {
        return new BuiltinToolProviders.WebToolProvider();
    }

    @Bean @ConditionalOnMissingBean(name = "llmToolProvider")
    public ToolProvider<Map<String, Object>> llmToolProvider() {
        return new BuiltinToolProviders.LlmToolProvider();
    }

    @Bean @ConditionalOnMissingBean(name = "databaseToolProvider")
    public ToolProvider<Map<String, Object>> databaseToolProvider() {
        return new BuiltinToolProviders.DatabaseToolProvider();
    }

    @Bean @ConditionalOnMissingBean(name = "mcpToolProvider")
    public ToolProvider<Map<String, Object>> mcpToolProvider() {
        return new BuiltinToolProviders.McpToolProvider();
    }

    @Bean @ConditionalOnMissingBean(name = "codeToolProvider")
    public ToolProvider<Map<String, Object>> codeToolProvider() {
        return new BuiltinToolProviders.CodeToolProvider();
    }

    @Bean @ConditionalOnMissingBean(name = "gitToolProvider")
    public ToolProvider<Map<String, Object>> gitToolProvider() {
        return new BuiltinToolProviders.GitToolProvider();
    }

    @Bean @ConditionalOnMissingBean(name = "documentToolProvider")
    public ToolProvider<Map<String, Object>> documentToolProvider() {
        return new BuiltinToolProviders.DocumentToolProvider();
    }

    @Bean @ConditionalOnMissingBean(name = "taskToolProvider")
    public ToolProvider<Map<String, Object>> taskToolProvider() {
        return new BuiltinToolProviders.TaskToolProvider();
    }

    @Bean @ConditionalOnMissingBean(name = "filePropellerBuilder")
    public PropellerBuilder<Map<String, Object>> filePropellerBuilder() {
        return new BuiltinPropellerBuilders.FilePropellerBuilder();
    }

    @Bean @ConditionalOnMissingBean(name = "directoryPropellerBuilder")
    public PropellerBuilder<Map<String, Object>> directoryPropellerBuilder() {
        return new BuiltinPropellerBuilders.DirectoryPropellerBuilder();
    }

    @Bean @ConditionalOnMissingBean(name = "webPropellerBuilder")
    public PropellerBuilder<Map<String, Object>> webPropellerBuilder() {
        return new BuiltinPropellerBuilders.WebPropellerBuilder();
    }

    @Bean @ConditionalOnMissingBean(name = "llmPropellerBuilder")
    public PropellerBuilder<Map<String, Object>> llmPropellerBuilder() {
        return new BuiltinPropellerBuilders.LlmPropellerBuilder();
    }

    @Bean @ConditionalOnMissingBean(name = "databasePropellerBuilder")
    public PropellerBuilder<Map<String, Object>> databasePropellerBuilder() {
        return new BuiltinPropellerBuilders.DatabasePropellerBuilder();
    }

    @Bean @ConditionalOnMissingBean(name = "mcpPropellerBuilder")
    public PropellerBuilder<Map<String, Object>> mcpPropellerBuilder() {
        return new BuiltinPropellerBuilders.McpPropellerBuilder();
    }

    @Bean @ConditionalOnMissingBean(name = "codePropellerBuilder")
    public PropellerBuilder<Map<String, Object>> codePropellerBuilder() {
        return new BuiltinPropellerBuilders.CodePropellerBuilder();
    }

    @Bean @ConditionalOnMissingBean(name = "gitPropellerBuilder")
    public PropellerBuilder<Map<String, Object>> gitPropellerBuilder() {
        return new BuiltinPropellerBuilders.GitPropellerBuilder();
    }

    @Bean @ConditionalOnMissingBean(name = "documentPropellerBuilder")
    public PropellerBuilder<Map<String, Object>> documentPropellerBuilder() {
        return new BuiltinPropellerBuilders.DocumentPropellerBuilder();
    }

    @Bean @ConditionalOnMissingBean(name = "taskPropellerBuilder")
    public PropellerBuilder<Map<String, Object>> taskPropellerBuilder() {
        return new BuiltinPropellerBuilders.TaskPropellerBuilder();
    }
}
