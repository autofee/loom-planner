package io.github.loom.planner.core.planner.tool;

import io.github.loom.planner.sdk.model.ToolInteractionMode;
import io.github.loom.planner.sdk.model.ToolResult;

import java.util.Map;
import java.util.Set;

public final class CodeTools {

    private CodeTools() {
    }

    private abstract static class CodeTool extends AbstractTool<Map<String, Object>> {
        protected CodeTool(String name, Set<String> tags, ToolInteractionMode mode) {
            super(name, tags, tags, mode, 0);
        }

        protected Map<String, Object> run(Map<String, Object> context, Map<String, Object> params, String command) {
            CommandExecutor executor = service(context, "loom.commandExecutor", CommandExecutor.class);
            if (executor == null) {
                return Map.of("success", false, "error", "CommandExecutor 未配置");
            }
            String workingDir = string(context, params, "workingDir", System.getProperty("user.dir"));
            long timeout = Long.parseLong(string(context, params, "timeoutMs", "60000"));
            return executor.execute(command, workingDir, timeout);
        }
    }

    public static final class ShellCommandTool extends CodeTool {
        public ShellCommandTool() {
            super("code.shell", Set.of("code", "shell", "command"), ToolInteractionMode.HUMAN_APPROVAL);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            String command = string(context, params, "command", "");
            Map<String, Object> result = run(context, params, command);
            boolean success = Boolean.TRUE.equals(result.get("success"));
            return success
                    ? ToolResult.ok(name(), result, result, 2.0F)
                    : ToolResult.fail(name(), String.valueOf(result.get("error")), 0.0F);
        }
    }

    public static final class JavaCompileTool extends CodeTool {
        public JavaCompileTool() {
            super("code.javaCompile", Set.of("code", "java", "compile"), ToolInteractionMode.AUTO);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            String source = string(context, params, "source", "src/main/java");
            Map<String, Object> result = run(context, params, "javac -d out " + source);
            boolean success = Boolean.TRUE.equals(result.get("success"));
            return success
                    ? ToolResult.ok(name(), result, result, 2.0F)
                    : ToolResult.fail(name(), String.valueOf(result.get("error")), 0.0F);
        }
    }

    public static final class PythonExecuteTool extends CodeTool {
        public PythonExecuteTool() {
            super("code.python", Set.of("code", "python", "execute"), ToolInteractionMode.AUTO);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            String script = string(context, params, "script", "");
            Map<String, Object> result = run(context, params, "python " + script);
            boolean success = Boolean.TRUE.equals(result.get("success"));
            return success
                    ? ToolResult.ok(name(), result, result, 2.0F)
                    : ToolResult.fail(name(), String.valueOf(result.get("error")), 0.0F);
        }
    }
}
