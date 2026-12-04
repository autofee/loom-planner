package io.github.loom.planner.core.planner.tool;

import io.github.loom.planner.sdk.model.ToolInteractionMode;
import io.github.loom.planner.sdk.model.ToolResult;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

public final class DirectoryTools {

    private DirectoryTools() {
    }

    private abstract static class DirectoryTool extends AbstractTool<Map<String, Object>> {
        protected DirectoryTool(String name, Set<String> tags, int priority) {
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
                throw new IOException("allowWrite=true is required for directory mutation");
            }
        }
    }

    public static final class DirectoryCreateTool extends DirectoryTool {
        public DirectoryCreateTool() { super("directory.create", Set.of("directory", "filesystem", "write"), 0); }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                requireWrite(context, params);
                Path target = resolve(context, params);
                Files.createDirectories(target);
                return ToolResult.ok(name(), "目录已创建: " + target, Map.of("path", target.toString()), 1.0F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }

    public static final class DirectoryListTool extends DirectoryTool {
        public DirectoryListTool() { super("directory.list", Set.of("directory", "filesystem", "read"), 0); }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                Path target = resolve(context, params);
                List<String> entries = new ArrayList<>();
                try (Stream<Path> stream = Files.list(target)) {
                    stream.sorted(Comparator.comparing(Path::toString)).forEach(path -> entries.add(path.toString()));
                }
                return ToolResult.ok(name(), entries, Map.of("path", target.toString(), "entries", entries), 0.5F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }

    public static final class DirectoryTreeTool extends DirectoryTool {
        public DirectoryTreeTool() { super("directory.tree", Set.of("directory", "filesystem", "read"), 0); }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                Path target = resolve(context, params);
                int maxDepth = Integer.parseInt(string(context, params, "maxDepth", "5"));
                List<String> entries = new ArrayList<>();
                try (Stream<Path> stream = Files.walk(target, maxDepth)) {
                    stream.sorted().forEach(path -> entries.add(target.relativize(path).toString()));
                }
                return ToolResult.ok(name(), entries, Map.of("entries", entries), 0.8F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }

    public static final class DirectoryDeleteTool extends DirectoryTool {
        public DirectoryDeleteTool() { super("directory.delete", Set.of("directory", "filesystem", "delete"), 0); }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                requireWrite(context, params);
                Path target = resolve(context, params);
                if (!bool(context, params, "recursive", false)) {
                    Files.deleteIfExists(target);
                } else {
                    try (Stream<Path> stream = Files.walk(target)) {
                        stream.sorted(Comparator.reverseOrder()).forEach(path -> {
                            try { Files.deleteIfExists(path); } catch (IOException ignored) { }
                        });
                    }
                }
                return ToolResult.ok(name(), "目录删除完成: " + target, Map.of("path", target.toString()), 1.0F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }

    public static final class DirectorySearchTool extends DirectoryTool {
        public DirectorySearchTool() { super("directory.search", Set.of("directory", "filesystem", "search"), 0); }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                Path target = resolve(context, params);
                String keyword = string(context, params, "keyword", "");
                int maxDepth = Integer.parseInt(string(context, params, "maxDepth", "10"));
                List<String> matches = new ArrayList<>();
                try (Stream<Path> stream = Files.walk(target, maxDepth)) {
                    stream.filter(Files::isRegularFile)
                            .filter(path -> path.toString().toLowerCase().contains(keyword.toLowerCase()))
                            .forEach(path -> matches.add(path.toString()));
                }
                return ToolResult.ok(name(), matches, Map.of("matches", matches), 0.8F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }
}
