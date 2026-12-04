package io.github.loom.planner.core.planner.tool;

import io.github.loom.planner.sdk.model.ToolInteractionMode;
import io.github.loom.planner.sdk.model.ToolResult;

import java.util.Map;
import java.util.Set;

public final class McpTools {

    private McpTools() {
    }

    private abstract static class McpTool extends AbstractTool<Map<String, Object>> {
        protected McpTool(String name, Set<String> tags, ToolInteractionMode mode) {
            super(name, tags, tags, mode, 0);
        }

        protected McpAdapter adapter(Map<String, Object> context) {
            return service(context, "loom.mcpAdapter", McpAdapter.class);
        }
    }

    public static final class McpListToolsTool extends McpTool {
        public McpListToolsTool() {
            super("mcp.listTools", Set.of("mcp", "tools", "discovery"), ToolInteractionMode.AUTO);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            McpAdapter adapter = adapter(context);
            if (adapter == null) {
                return ToolResult.fail(name(), "McpAdapter 未配置", 0.0F);
            }
            Object tools = adapter.listTools(params);
            return ToolResult.ok(name(), tools, Map.of("tools", tools), 0.5F);
        }
    }

    public static final class McpCallToolTool extends McpTool {
        public McpCallToolTool() {
            super("mcp.callTool", Set.of("mcp", "tools", "invoke"), ToolInteractionMode.HUMAN_APPROVAL);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            McpAdapter adapter = adapter(context);
            if (adapter == null) {
                return ToolResult.fail(name(), "McpAdapter 未配置", 0.0F);
            }
            String toolName = string(context, params, "toolName", "");
            Object result = adapter.callTool(toolName, params);
            return ToolResult.ok(name(), result, Map.of("toolName", toolName), 1.0F);
        }
    }

    public static final class McpReadResourceTool extends McpTool {
        public McpReadResourceTool() {
            super("mcp.readResource", Set.of("mcp", "resource", "read"), ToolInteractionMode.AUTO);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            McpAdapter adapter = adapter(context);
            if (adapter == null) {
                return ToolResult.fail(name(), "McpAdapter 未配置", 0.0F);
            }
            String uri = string(context, params, "uri", "");
            Object result = adapter.readResource(uri);
            return ToolResult.ok(name(), result, Map.of("uri", uri), 0.5F);
        }
    }
}
