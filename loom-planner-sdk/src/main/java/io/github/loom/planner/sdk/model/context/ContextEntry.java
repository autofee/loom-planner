package io.github.loom.planner.sdk.model.context;

import io.github.loom.planner.sdk.model.Metrics;

import java.time.Instant;
import java.util.List;
import java.util.Set;

public record ContextEntry(
        String id,
        ContextLayer layer,
        String key,
        String content,
        String source,
        float confidence,
        Set<String> tags,
        List<String> evidenceIds,
        Instant createdAt,
        Metrics metrics
) {

    public ContextEntry(
            String id,
            ContextLayer layer,
            String key,
            String content,
            String source,
            float confidence,
            Set<String> tags,
            List<String> evidenceIds,
            Instant createdAt
    ) {
        this(id, layer, key, content, source, confidence, tags, evidenceIds, createdAt, null);
    }

    public ContextEntry {
        id = id == null || id.isBlank() ? java.util.UUID.randomUUID().toString() : id;
        layer = layer == null ? ContextLayer.RESOURCE : layer;
        key = key == null ? "" : key;
        content = content == null ? "" : content;
        source = source == null ? "" : source;
        tags = tags == null ? Set.of() : Set.copyOf(tags);
        evidenceIds = evidenceIds == null ? List.of() : List.copyOf(evidenceIds);
        createdAt = createdAt == null ? Instant.now() : createdAt;
    }
}
