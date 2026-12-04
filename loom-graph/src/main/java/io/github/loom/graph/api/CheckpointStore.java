package io.github.loom.graph.api;
import io.github.loom.graph.model.Checkpoint;

public interface CheckpointStore<K, S> {

    void save(K key, String nodeId, S state);

    Checkpoint<S> load(K key);

    void clear(K key);
}
