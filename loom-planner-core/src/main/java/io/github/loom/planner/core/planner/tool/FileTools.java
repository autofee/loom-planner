package io.github.loom.planner.core.planner.tool;

import io.github.loom.planner.sdk.model.ToolInteractionMode;
import io.github.loom.planner.sdk.model.ToolResult;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Set;

public final class FileTools {

    private FileTools() {
    }

    private abstract static class FileTool extends AbstractTool<Map<String, Object>> {
        protected FileTool(String name, Set<String> tags, int priority) {
            super(name, tags, tags, ToolInteractionMode.AUTO, priority);
        }

        protected Path resolve(Map<String, Object> context, Map<String, Object> params) throws IOException {
            String root = string(context, params, "root", System.getProperty("user.dir"));
            String relative = string(context, params, "path", "");
            Path base = Path.of(root).toAbsolutePath().normalize();
            Path target = base.resolve(relative).normalize();
            if (!target.startsWith(base)) {
                throw new IOException("path escapes workspace root");
            }
            return target;
        }

        protected void requireWrite(Map<String, Object> context, Map<String, Object> params) throws IOException {
            if (!bool(context, params, "allowWrite", false)) {
                throw new IOException("allowWrite=true is required for file mutation");
            }
        }
    }

    public static final class FileCreateTool extends FileTool {
        public FileCreateTool() { super("file.create", Set.of("file", "filesystem", "write"), 0); }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                requireWrite(context, params);
                Path target = resolve(context, params);
                String content = string(context, params, "content", "");
                if (target.getParent() != null) {
                    Files.createDirectories(target.getParent());
                }
                Files.writeString(target, content, StandardCharsets.UTF_8);
                return ToolResult.ok(name(), "文件已创建: " + target, Map.of("path", target.toString()), 1.0F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }

    public static final class FileReadTool extends FileTool {
        public FileReadTool() { super("file.read", Set.of("file", "filesystem", "read"), 0); }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                Path target = resolve(context, params);
                String content = Files.readString(target, StandardCharsets.UTF_8);
                return ToolResult.ok(name(), content, Map.of("path", target.toString()), 0.5F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }

    public static final class FileModifyTool extends FileTool {
        public FileModifyTool() { super("file.modify", Set.of("file", "filesystem", "write"), 0); }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                requireWrite(context, params);
                Path target = resolve(context, params);
                String oldText = string(context, params, "oldText", "");
                String newText = string(context, params, "newText", "");
                String content = Files.readString(target, StandardCharsets.UTF_8);
                if (!content.contains(oldText)) {
                    return ToolResult.fail(name(), "oldText not found", 0.0F);
                }
                Files.writeString(target, content.replace(oldText, newText), StandardCharsets.UTF_8);
                return ToolResult.ok(name(), "文件已修改: " + target, Map.of("path", target.toString()), 1.0F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }

    public static final class FileAppendTool extends FileTool {
        public FileAppendTool() { super("file.append", Set.of("file", "filesystem", "write"), 0); }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                requireWrite(context, params);
                Path target = resolve(context, params);
                String content = string(context, params, "content", "");
                if (target.getParent() != null) {
                    Files.createDirectories(target.getParent());
                }
                Files.writeString(target, content, StandardCharsets.UTF_8,
                        java.nio.file.StandardOpenOption.CREATE,
                        java.nio.file.StandardOpenOption.APPEND);
                return ToolResult.ok(name(), "内容已追加: " + target, Map.of("path", target.toString()), 1.0F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }

    public static final class FileDeleteTool extends FileTool {
        public FileDeleteTool() { super("file.delete", Set.of("file", "filesystem", "delete"), 0); }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                requireWrite(context, params);
                Path target = resolve(context, params);
                boolean deleted = Files.deleteIfExists(target);
                return ToolResult.ok(name(), deleted ? "文件已删除: " + target : "文件不存在", Map.of("deleted", deleted), 1.0F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }

    public static final class FileCopyTool extends FileTool {
        public FileCopyTool() { super("file.copy", Set.of("file", "filesystem", "write"), 0); }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                requireWrite(context, params);
                Path source = resolve(context, params);
                Path target = resolve(context, Map.of("path", string(context, params, "target", "")));
                Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
                return ToolResult.ok(name(), "文件已复制", Map.of("from", source.toString(), "to", target.toString()), 1.0F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }

    public static final class FileMoveTool extends FileTool {
        public FileMoveTool() { super("file.move", Set.of("file", "filesystem", "write"), 0); }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                requireWrite(context, params);
                Path source = resolve(context, params);
                Path target = resolve(context, Map.of("path", string(context, params, "target", "")));
                Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
                return ToolResult.ok(name(), "文件已移动", Map.of("from", source.toString(), "to", target.toString()), 1.0F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }

    public static final class FileExistsTool extends FileTool {
        public FileExistsTool() { super("file.exists", Set.of("file", "filesystem", "read"), 0); }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                Path target = resolve(context, params);
                boolean exists = Files.exists(target);
                return ToolResult.ok(name(), exists, Map.of("path", target.toString(), "exists", exists), 0.2F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }

    public static final class FileInfoTool extends FileTool {
        public FileInfoTool() { super("file.info", Set.of("file", "filesystem", "read"), 0); }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                Path target = resolve(context, params);
                Map<String, Object> info = Map.of(
                        "path", target.toString(),
                        "size", Files.size(target),
                        "directory", Files.isDirectory(target),
                        "regularFile", Files.isRegularFile(target)
                );
                return ToolResult.ok(name(), info, info, 0.2F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }
}
