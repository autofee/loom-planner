package io.github.loom.graph.core;
import io.github.loom.graph.api.Node;
import io.github.loom.graph.core.StateGraph;
import io.github.loom.graph.model.NodeOutcome;
import io.github.loom.graph.model.RunResult;
import io.github.loom.graph.model.StepRequest;
import io.github.loom.graph.model.StepResult;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StateGraphTest {

    @Test
    void shouldFollowConditionalEdgeAndReachTerminal() {
        StateGraph<Map<String, Object>, String> graph = StateGraph
                .<Map<String, Object>, String>builder()
                .node(new Node<>() {
                    @Override
                    public String id() {
                        return "start";
                    }

                    @Override
                    public NodeOutcome<String> execute(String state, Map<String, Object> context) {
                        return NodeOutcome.next("processed");
                    }
                })
                .node(new Node<>() {
                    @Override
                    public String id() {
                        return "done";
                    }

                    @Override
                    public NodeOutcome<String> execute(String state, Map<String, Object> context) {
                        return NodeOutcome.terminal(state);
                    }
                })
                .edge("start", "done", (state, context) -> "processed".equals(state))
                .terminal("done")
                .build();

        RunResult<String> result = graph.run("start", "initial", Map.of());

        assertEquals("done", result.endNodeId());
        assertEquals("processed", result.state());
        assertEquals(2, result.steps());
    }

    @Test
    void shouldExposeStepTransition() {
        StateGraph<Map<String, Object>, String> graph = StateGraph
                .<Map<String, Object>, String>builder()
                .node(new Node<>() {
                    @Override
                    public String id() {
                        return "only";
                    }

                    @Override
                    public NodeOutcome<String> execute(String state, Map<String, Object> context) {
                        return NodeOutcome.terminal(state);
                    }
                })
                .terminal("only")
                .build();

        StepResult<String> step = graph.step(new StepRequest<>("only", "state", Map.of()));

        assertTrue(step.terminal());
        assertFalse(step.nextNodeId() != null);
        assertEquals("state", step.state());
    }
}
