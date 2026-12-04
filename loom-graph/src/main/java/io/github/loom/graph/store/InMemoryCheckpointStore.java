package io.github.loom.graph.store;
import io.github.loom.graph.api.CheckpointStore;
import io.github.loom.graph.model.Checkpoint;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryCheckpointStore<K, S> implements CheckpointStore<K, S> {

    private final Map<K, Checkpoint<S>> store = new ConcurrentHashMap<>();

    @Override
    public void save(K key, String nodeId, S state) {
        Checkpoint<S> previous = store.get(key);
        long version = previous == null ? 1L : previous.version() + 1;
        store.put(key, Checkpoint.of(nodeId, state, version));
    }

    @Override
    public Checkpoint<S> load(K key) {
        return store.get(key);
    }

    @Override
    public void clear(K key) {
        store.remove(key);
    }
}
