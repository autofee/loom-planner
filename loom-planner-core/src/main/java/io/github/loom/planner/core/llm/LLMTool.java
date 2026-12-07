package io.github.loom.planner.core.llm;

import java.util.Map;

public interface LLMTool {

    String name();

    String description();

    Map<String, Object> inputSchema();

    String invoke(Map<String, Object> context, Map<String, Object> arguments);
}
