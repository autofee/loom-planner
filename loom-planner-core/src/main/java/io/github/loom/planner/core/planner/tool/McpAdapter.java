package io.github.loom.planner.core.planner.tool;

import java.util.List;
import java.util.Map;

public interface McpAdapter {

    List<Map<String, Object>> listTools(Map<String, Object> options);

    Object callTool(String toolName, Map<String, Object> arguments);

    Object readResource(String uri);
}
