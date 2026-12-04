package io.github.loom.planner.core.planner.tool;

import io.github.loom.planner.sdk.model.ToolInteractionMode;
import io.github.loom.planner.sdk.model.ToolResult;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

public final class SearchTools {

    private SearchTools() {
    }

    private abstract static class SearchTool extends AbstractTool<Map<String, Object>> {
        protected SearchTool(String name, Set<String> tags, int priority) {
            super(name, tags, tags, ToolInteractionMode.AUTO, priority);
        }

        protected Path root(Map<String, Object> context, Map<String, Object> params) throws IOException {
            String root = string(context, params, "root", System.getProperty("user.dir"));
            return Path.of(root).toAbsolutePath().normalize();
        }
    }

    public static final class GlobSearchTool extends SearchTool {
        public GlobSearchTool() { super("search.glob", Set.of("search", "glob", "filesystem"), 0); }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                Path root = root(context, params);
                String suffix = string(context, params, "suffix", "");
                int maxDepth = Integer.parseInt(string(context, params, "maxDepth", "10"));
                List<String> matches = new ArrayList<>();
                try (Stream<Path> stream = Files.walk(root, maxDepth)) {
                    stream.filter(Files::isRegularFile)
                            .filter(path -> suffix.isEmpty() || path.toString().endsWith(suffix))
                            .forEach(path -> matches.add(root.relativize(path).toString()));
                }
                return ToolResult.ok(name(), matches, Map.of("matches", matches), 0.8F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }

    public static final class GrepSearchTool extends SearchTool {
        public GrepSearchTool() { super("search.grep", Set.of("search", "grep", "code"), 0); }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                Path root = root(context, params);
                String keyword = string(context, params, "keyword", "");
                int maxDepth = Integer.parseInt(string(context, params, "maxDepth", "10"));
                List<Map<String, Object>> matches = new ArrayList<>();
                try (Stream<Path> stream = Files.walk(root, maxDepth)) {
                    stream.filter(Files::isRegularFile).forEach(path -> {
                        try {
                            String content = Files.readString(path, StandardCharsets.UTF_8);
                            int index = content.indexOf(keyword);
                            if (index >= 0) {
                                matches.add(Map.of(
                                        "path", root.relativize(path).toString(),
                                        "line", content.substring(0, index).split("\n", -1).length
                                ));
                            }
                        } catch (Exception ignored) { }
                    });
                }
                return ToolResult.ok(name(), matches, Map.of("matches", matches), 1.0F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }

    public static final class TextSearchTool extends SearchTool {
        public TextSearchTool() { super("search.text", Set.of("search", "text"), 0); }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            String text = string(context, params, "text", "");
            String keyword = string(context, params, "keyword", "");
            boolean found = text.contains(keyword);
            return ToolResult.ok(name(), found, Map.of("found", found), 0.1F);
        }
    }
}
