package io.github.loom.planner.core.planner.tool;

import io.github.loom.planner.sdk.model.ToolInteractionMode;
import io.github.loom.planner.sdk.model.ToolResult;

import java.util.Map;
import java.util.Set;

public final class GitTools {

    private GitTools() {
    }

    private abstract static class GitTool extends AbstractTool<Map<String, Object>> {
        protected GitTool(String name, Set<String> tags, ToolInteractionMode mode) {
            super(name, tags, tags, mode, 0);
        }

        protected ToolResult runGit(Map<String, Object> context, Map<String, Object> params, String gitCommand) {
            CommandExecutor executor = service(context, "loom.commandExecutor", CommandExecutor.class);
            if (executor == null) {
                return ToolResult.fail(name(), "CommandExecutor 未配置", 0.0F);
            }
            String workingDir = string(context, params, "workingDir", System.getProperty("user.dir"));
            Map<String, Object> result = executor.execute("git " + gitCommand, workingDir, 60000L);
            boolean success = Boolean.TRUE.equals(result.get("success"));
            return success
                    ? ToolResult.ok(name(), result, result, 1.0F)
                    : ToolResult.fail(name(), String.valueOf(result.get("error")), 0.0F);
        }
    }

    public static final class GitStatusTool extends GitTool {
        public GitStatusTool() { super("git.status", Set.of("git", "vcs", "read"), ToolInteractionMode.AUTO); }

        @Override public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            return runGit(context, params, "status --short");
        }
    }

    public static final class GitDiffTool extends GitTool {
        public GitDiffTool() { super("git.diff", Set.of("git", "vcs", "read"), ToolInteractionMode.AUTO); }

        @Override public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            return runGit(context, params, "diff");
        }
    }

    public static final class GitLogTool extends GitTool {
        public GitLogTool() { super("git.log", Set.of("git", "vcs", "read"), ToolInteractionMode.AUTO); }

        @Override public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            return runGit(context, params, "log --oneline -20");
        }
    }

    public static final class GitCommitTool extends GitTool {
        public GitCommitTool() { super("git.commit", Set.of("git", "vcs", "write"), ToolInteractionMode.HUMAN_APPROVAL); }

        @Override public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            String message = string(context, params, "message", "chore: auto commit");
            return runGit(context, params, "commit -m \"" + message + "\"");
        }
    }
}
