package io.github.loom.graph.model;

public record StepRequest<C, S>(String nodeId, S state, C context) {
}
