package io.github.loom.planner.sdk.model.report;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

public record Evidence(
        String id,
        String source,
        String kind,
        String content,
        Set<String> tags,
        float confidence,
        Set<String> conflicts
) {

    public static final String KIND_TOOL_OUTPUT = "TOOL_OUTPUT";
    public static final String KIND_STATE_UPDATE = "STATE_UPDATE";
    public static final String KIND_CONTEXT = "CONTEXT";

    public Evidence {
        id = id == null || id.isBlank() ? UUID.randomUUID().toString() : id;
        source = source == null ? "" : source;
        kind = kind == null || kind.isBlank() ? KIND_CONTEXT : kind;
        content = content == null ? "" : content;
        tags = tags == null ? Set.of() : Set.copyOf(tags);
        conflicts = conflicts == null ? Set.of() : Set.copyOf(conflicts);
    }

    public static Evidence tool(String toolId, Object output) {
        return new Evidence(
                UUID.randomUUID().toString(),
                toolId == null ? "tool" : toolId,
                KIND_TOOL_OUTPUT,
                String.valueOf(output),
                Set.of("tool", toolId == null ? "unknown" : toolId),
                0.9F,
                Set.of()
        );
    }

    public static Evidence state(String toolId, String key, Object value) {
        Set<String> tags = new LinkedHashSet<>();
        tags.add("state");
        if (key != null && !key.isBlank()) {
            tags.add(key);
        }
        if (toolId != null && !toolId.isBlank()) {
            tags.add(toolId);
        }
        return new Evidence(
                UUID.randomUUID().toString(),
                toolId == null ? "tool" : toolId,
                KIND_STATE_UPDATE,
                (key == null ? "" : key + "=") + value,
                tags,
                0.8F,
                Set.of()
        );
    }

    public static Evidence context(String source, String content) {
        return new Evidence(
                UUID.randomUUID().toString(),
                source == null ? "context" : source,
                KIND_CONTEXT,
                content,
                Set.of("context"),
                0.7F,
                Set.of()
        );
    }

    public Evidence withConflicts(Set<String> otherIds) {
        Set<String> next = new LinkedHashSet<>(conflicts);
        if (otherIds != null) {
            next.addAll(otherIds);
        }
        return new Evidence(id, source, kind, content, tags, confidence, next);
    }
}
