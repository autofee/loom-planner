package io.github.loom.graph.model;

import java.time.Instant;

public record Checkpoint<S>(String nodeId, S state, long version, Instant updatedAt) {

    public static <S> Checkpoint<S> of(String nodeId, S state, long version) {
        return new Checkpoint<>(nodeId, state, version, Instant.now());
    }
}
