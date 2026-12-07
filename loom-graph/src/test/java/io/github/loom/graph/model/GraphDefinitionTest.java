package io.github.loom.graph.model;

import io.github.loom.graph.exception.GraphException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GraphDefinitionTest {

    @Test
    void shouldReturnTopologicalOrder() {
        GraphDefinition definition = GraphDefinition.builder("g1", "图", "entity", "input", "output")
                .goalPattern("图")
                .node(GraphDefinition.Node.of("a", "tool.a"))
                .node(GraphDefinition.Node.of("b", "tool.b").asTerminal())
                .edge("a", "b")
                .build();

        List<String> order = definition.topologicalOrder().stream()
                .map(GraphDefinition.Node::id)
                .toList();

        assertEquals(List.of("a", "b"), order);
    }

    @Test
    void shouldRejectCycle() {
        assertThrows(GraphException.class, () -> GraphDefinition.builder("g2", "环", "entity", "input", "output")
                .node(GraphDefinition.Node.of("a", "tool.a"))
                .node(GraphDefinition.Node.of("b", "tool.b").asTerminal())
                .edge("a", "b")
                .edge("b", "a")
                .build());
    }
}
