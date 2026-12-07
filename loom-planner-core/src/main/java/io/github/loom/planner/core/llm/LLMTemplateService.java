package io.github.loom.planner.core.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.loom.planner.core.planner.template.DefaultPlanTemplate;
import io.github.loom.planner.sdk.api.PlanTemplate;
import io.github.loom.planner.sdk.api.ToolRegistry;
import io.github.loom.planner.sdk.model.PlanRequest;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class LLMTemplateService {

    private final LLMClient client;
    private final LLMPromptLoader prompts;
    private final ToolRegistry<Map<String, Object>> toolRegistry;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public LLMTemplateService(
            LLMClient client,
            LLMPromptLoader prompts,
            ToolRegistry<Map<String, Object>> toolRegistry
    ) {
        this.client = client;
        this.prompts = prompts;
        this.toolRegistry = toolRegistry;
    }

    public PlanTemplate<Map<String, Object>> buildTemplate(PlanRequest request, Map<String, Object> context) {
        if (!client.available()) {
            return null;
        }
        try {
            String response = client.chat(
                    prompts.system("template.system"),
                    userPrompt(request),
                    context
            );
            JsonNode root = objectMapper.readTree(LLMJson.strip(response));
            String name = text(root, "name", "LLM 模板-" + request.masterGoal());
            String strategy = text(root, "strategy", "LLM");
            Set<String> keywords = new LinkedHashSet<>();
            keywords.add(request.masterGoal());
            JsonNode keywordNodes = root.path("keywords");
            if (keywordNodes.isArray()) {
                for (JsonNode node : keywordNodes) {
                    keywords.add(node.asText());
                }
            }

            List<DefaultPlanTemplate.Node> nodes = new ArrayList<>();
            JsonNode tasks = root.path("tasks");
            if (!tasks.isArray()) {
                return null;
            }
            for (JsonNode task : tasks) {
                String taskName = text(task, "name", "子任务");
                String goal = text(task, "goal", taskName);
                nodes.add(DefaultPlanTemplate.Node.of(taskName, goal));
            }
            if (nodes.isEmpty()) {
                return null;
            }

            return new DefaultPlanTemplate<>(
                    "llm." + request.masterGoal().hashCode(),
                    name,
                    strategy,
                    80,
                    keywords,
                    nodes,
                    List.of(),
                    null
            );
        } catch (Exception ignored) {
            return null;
        }
    }

    private String userPrompt(PlanRequest request) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("goal: ").append(request.masterGoal()).append('\n');
        prompt.append("tools:\n");
        for (Map.Entry<String, Object> entry : request.inputs().entrySet()) {
            prompt.append("- ").append(entry.getKey()).append('=').append(entry.getValue()).append('\n');
        }
        prompt.append("availableTools:\n");
        toolRegistry.all().forEach(tool -> prompt.append("- ").append(tool.name())
                .append(" entity=").append(tool.entity())
                .append(" output=").append(tool.output())
                .append('\n'));
        return prompt.toString();
    }

    private String text(JsonNode node, String field, String fallback) {
        JsonNode value = node.path(field);
        String result = value.isMissingNode() || value.isNull() ? "" : value.asText().trim();
        return result.isEmpty() ? fallback : result;
    }
}
