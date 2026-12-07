package io.github.loom.planner.core.llm;

import io.github.loom.planner.sdk.api.ToolRegistry;

import java.util.Map;

public class LLMToolService {

    private final LLMClient client;
    private final LLMPromptLoader prompts;
    private final LLMToolRegistry registry;

    public LLMToolService(
            LLMClient client,
            LLMPromptLoader prompts,
            LLMToolRegistry registry
    ) {
        this.client = client;
        this.prompts = prompts;
        this.registry = registry;
    }

    public LLMToolRegistry registry() {
        return registry;
    }

    public void registerTools(ToolRegistry<Map<String, Object>> toolRegistry) {
        toolRegistry.all().forEach(tool ->
                registry.register(new ToolLLMToolAdapter(tool)));
    }

    public String chatWithTools(String userPrompt, Map<String, Object> context) {
        if (!client.available()) {
            return "";
        }
        return client.chat(prompts.system("tool.system"), userPrompt, context);
    }

    public String invoke(String toolName, Map<String, Object> context, Map<String, Object> arguments) {
        LLMTool tool = registry.find(toolName);
        if (tool == null) {
            return "Unknown LLM tool: " + toolName;
        }
        return tool.invoke(context, arguments);
    }
}
