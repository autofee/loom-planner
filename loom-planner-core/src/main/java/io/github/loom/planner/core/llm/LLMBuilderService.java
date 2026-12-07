package io.github.loom.planner.core.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.loom.planner.sdk.api.Propeller;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.api.ToolRegistry;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.ToolExecutionMode;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class LLMBuilderService {

    private final LLMClient client;
    private final LLMPromptLoader prompts;
    private final ToolRegistry<Map<String, Object>> toolRegistry;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public LLMBuilderService(
            LLMClient client,
            LLMPromptLoader prompts,
            ToolRegistry<Map<String, Object>> toolRegistry
    ) {
        this.client = client;
        this.prompts = prompts;
        this.toolRegistry = toolRegistry;
    }

    public Propeller<Map<String, Object>> build(
            Plan<Map<String, Object>> plan,
            ToolRegistry<Map<String, Object>> registry
    ) {
        if (!client.available()) {
            return null;
        }
        try {
            String response = client.chat(prompts.system("builder.system"), userPrompt(plan), plan.context());
            JsonNode root = objectMapper.readTree(LLMJson.strip(response));
            JsonNode toolsNode = root.path("tools");
            if (!toolsNode.isArray() || toolsNode.isEmpty()) {
                return null;
            }

            Set<String> selected = new LinkedHashSet<>();
            for (JsonNode node : toolsNode) {
                String name = node.asText();
                if (!toolRegistry.findByName(name).isEmpty()) {
                    selected.add(name);
                }
            }
            if (selected.isEmpty()) {
                return null;
            }

            List<Tool<Map<String, Object>>> tools = new ArrayList<>();
            for (String name : selected) {
                tools.addAll(toolRegistry.findByName(name));
            }
            List<Tool<Map<String, Object>>> pendingTools = List.copyOf(tools);
            return new Propeller<>() {
                @Override public String name() { return "llm-builder"; }
                @Override public String goal() { return plan.name(); }
                @Override public String entity() { return plan.request().masterGoal(); }
                @Override public String input() { return plan.request().inputs().keySet().toString(); }
                @Override public String output() { return plan.name() + "-result"; }
                @Override public Set<String> tags() { return Set.of("llm", "builder"); }
                @Override public List<Tool<Map<String, Object>>> pendingTools() { return pendingTools; }
                @Override public ToolExecutionMode toolExecutionMode() { return ToolExecutionMode.FIRST_SUCCESS; }
                @Override public float progressWeight() { return 1.0F; }
                @Override public int priority() { return 5; }
            };
        } catch (Exception ignored) {
            return null;
        }
    }

    private String userPrompt(Plan<Map<String, Object>> plan) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("goal: ").append(plan.request().masterGoal()).append('\n');
        prompt.append("plan: ").append(plan.name()).append('\n');
        prompt.append("tools:\n");
        for (Tool<Map<String, Object>> tool : toolRegistry.all()) {
            prompt.append("- ")
                    .append(tool.name())
                    .append(" entity=").append(tool.entity())
                    .append(" input=").append(tool.input())
                    .append(" output=").append(tool.output())
                    .append('\n');
        }
        return prompt.toString();
    }
}
