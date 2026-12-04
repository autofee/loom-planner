package io.github.loom.graph.model;

public record NodeOutcome<S>(S state, String nextHint, boolean terminal) {

    public static <S> NodeOutcome<S> next(S state) {
        return new NodeOutcome<>(state, null, false);
    }

    public static <S> NodeOutcome<S> next(S state, String hint) {
        return new NodeOutcome<>(state, hint, false);
    }

    public static <S> NodeOutcome<S> terminal(S state) {
        return new NodeOutcome<>(state, null, true);
    }
}
