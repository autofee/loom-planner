package io.github.loom.graph.api;
import io.github.loom.graph.model.NodeOutcome;

public interface Node<C, S> {

    String id();

    NodeOutcome<S> execute(S state, C context);
}
