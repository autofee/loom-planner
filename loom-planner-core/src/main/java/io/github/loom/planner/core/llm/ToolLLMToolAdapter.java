package io.github.loom.planner.core.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.model.ToolResult;

import java.util.LinkedHashMap;
import java.util.Map;

public class ToolLLMToolAdapter implements LLMTool {

    private final Tool<Map<String, Object>> delegate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ToolLLMToolAdapter(Tool<Map<String, Object>> delegate) {
        this.delegate = delegate;
    }

    @Override
    public String name() {
        return delegate.name();
    }

    @Override
    public String description() {
        return "entity=" + delegate.entity()
                + ", input=" + delegate.input()
                + ", output=" + delegate.output()
                + ", tags=" + delegate.tags();
    }

    @Override
    public Map<String, Object> inputSchema() {
        Map<String, Object> properties = new LinkedHashMap<>();
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("additionalProperties", true);
        return schema;
    }

    @Override
    public String invoke(Map<String, Object> context, Map<String, Object> arguments) {
        ToolResult result = delegate.execute(context, arguments);
        if (!result.success()) {
            return "TOOL_FAILED: " + result.error();
        }
        try {
            return objectMapper.writeValueAsString(result.output());
        } catch (Exception exception) {
            return String.valueOf(result.output());
        }
    }
}
