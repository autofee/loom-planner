package io.github.loom.planner.core.llm;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class LLMToolRegistry {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, LLMTool> tools = new LinkedHashMap<>();

    public void register(LLMTool tool) {
        if (tool == null || tool.name() == null || tool.name().isBlank()) {
            return;
        }
        tools.put(tool.name(), tool);
    }

    public LLMTool find(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        LLMTool direct = tools.get(name);
        if (direct != null) {
            return direct;
        }
        for (LLMTool tool : tools.values()) {
            if (externalName(tool).equals(name)) {
                return tool;
            }
        }
        return null;
    }

    public String externalName(LLMTool tool) {
        return tool.name().replaceAll("[^a-zA-Z0-9_-]", "_");
    }

    public List<LLMTool> all() {
        return List.copyOf(tools.values());
    }

    public List<Map<String, Object>> definitions() {
        List<Map<String, Object>> definitions = new ArrayList<>();
        for (LLMTool tool : tools.values()) {
            Map<String, Object> function = new LinkedHashMap<>();
            function.put("name", externalName(tool));
            function.put("description", "llmName=" + externalName(tool)
                    + ", toolName=" + tool.name() + "; " + tool.description());
            function.put("parameters", tool.inputSchema());

            Map<String, Object> definition = new LinkedHashMap<>();
            definition.put("type", "function");
            definition.put("function", function);
            definitions.add(definition);
        }
        return definitions;
    }

    public String invoke(String name, Map<String, Object> context, String argumentsJson) {
        LLMTool tool = find(name);
        if (tool == null) {
            return "Unknown LLM tool: " + name;
        }
        try {
            Map<String, Object> arguments = argumentsJson == null || argumentsJson.isBlank()
                    ? Map.of()
                    : objectMapper.readValue(argumentsJson, new TypeReference<>() {
                    });
            return tool.invoke(context, arguments);
        } catch (Exception exception) {
            return "Invalid tool arguments: " + exception.getMessage();
        }
    }
}
