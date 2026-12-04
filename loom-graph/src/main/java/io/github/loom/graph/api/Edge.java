package io.github.loom.graph.api;

import java.util.function.BiPredicate;

public interface Edge<C, S> {

    String from();

    String to();

    boolean matches(S state, C context);

    default int priority() {
        return 0;
    }

    static <C, S> Edge<C, S> of(String from, String to, BiPredicate<S, C> condition) {
        return new Edge<>() {
            @Override
            public String from() {
                return from;
            }

            @Override
            public String to() {
                return to;
            }

            @Override
            public boolean matches(S state, C context) {
                return condition.test(state, context);
            }
        };
    }

    static <C, S> Edge<C, S> of(String from, String to, int priority, BiPredicate<S, C> condition) {
        Edge<C, S> edge = of(from, to, condition);
        return new Edge<>() {
            @Override
            public String from() {
                return edge.from();
            }

            @Override
            public String to() {
                return edge.to();
            }

            @Override
            public boolean matches(S state, C context) {
                return edge.matches(state, context);
            }

            @Override
            public int priority() {
                return priority;
            }
        };
    }
}
