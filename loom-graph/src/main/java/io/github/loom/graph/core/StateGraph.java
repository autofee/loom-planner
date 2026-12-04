package io.github.loom.graph.core;
import io.github.loom.graph.api.CheckpointStore;
import io.github.loom.graph.api.Edge;
import io.github.loom.graph.api.Node;
import io.github.loom.graph.api.StateMachine;
import io.github.loom.graph.exception.GraphException;
import io.github.loom.graph.model.NodeOutcome;
import io.github.loom.graph.model.RunResult;
import io.github.loom.graph.model.StepRequest;
import io.github.loom.graph.model.StepResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiPredicate;

public final class StateGraph<C, S> implements StateMachine<C, S> {

    private final Map<String, Node<C, S>> nodes = new ConcurrentHashMap<>();
    private final Map<String, List<Edge<C, S>>> edgesByFrom = new ConcurrentHashMap<>();
    private final Set<String> terminalNodes = ConcurrentHashMap.newKeySet();
    private final CheckpointStore<String, S> checkpointStore;
    private final String runId;
    private final int maxSteps;

    private StateGraph(Builder<C, S> builder) {
        this.nodes.putAll(builder.nodes);
        builder.edges.forEach((from, edges) ->
                this.edgesByFrom.put(from, new CopyOnWriteArrayList<>(edges)));
        this.terminalNodes.addAll(builder.terminalNodes);
        this.checkpointStore = builder.checkpointStore;
        this.runId = builder.runId;
        this.maxSteps = builder.maxSteps;
    }

    public static <C, S> Builder<C, S> builder() {
        return new Builder<>();
    }

    @Override
    public synchronized StepResult<S> step(StepRequest<C, S> request) {
        Node<C, S> node = nodes.get(request.nodeId());
        if (node == null) {
            throw new GraphException("Unknown node: " + request.nodeId());
        }

        NodeOutcome<S> outcome = node.execute(request.state(), request.context());
        S nextState = outcome.state();

        if (outcome.terminal() || terminalNodes.contains(request.nodeId())) {
            return new StepResult<>(request.nodeId(), nextState, null, outcome.nextHint(), null, true);
        }

        List<Edge<C, S>> matched = edgesByFrom.getOrDefault(request.nodeId(), List.of()).stream()
                .filter(edge -> edge.matches(nextState, request.context()))
                .sorted(Comparator.comparingInt(Edge<C, S>::priority).reversed())
                .toList();

        if (matched.isEmpty()) {
            throw new GraphException("No matching edge from node: " + request.nodeId());
        }

        Edge<C, S> edge = matched.get(0);
        if (!nodes.containsKey(edge.to())) {
            throw new GraphException("Edge points to unknown node: " + edge.to());
        }

        return new StepResult<>(
                request.nodeId(),
                nextState,
                edge.to(),
                outcome.nextHint(),
                edge.from() + "->" + edge.to(),
                false
        );
    }

    @Override
    public RunResult<S> run(String startNodeId, S initialState, C context) {
        if (!nodes.containsKey(startNodeId)) {
            throw new GraphException("Unknown start node: " + startNodeId);
        }

        String current = startNodeId;
        S state = initialState;
        int steps = 0;

        while (current != null && steps < maxSteps) {
            StepResult<S> result = step(new StepRequest<>(current, state, context));
            state = result.state();
            steps++;

            if (checkpointStore != null) {
                String checkpointNode = result.terminal() ? current : result.nextNodeId();
                checkpointStore.save(runId, checkpointNode, state);
            }

            if (result.terminal()) {
                return new RunResult<>(startNodeId, current, state, steps, "TERMINAL");
            }
            current = result.nextNodeId();
        }

        if (steps >= maxSteps) {
            throw new GraphException("Max steps exceeded: " + maxSteps);
        }
        return new RunResult<>(startNodeId, null, state, steps, "NO_TRANSITION");
    }

    public synchronized void addNode(Node<C, S> node) {
        nodes.put(node.id(), node);
    }

    public synchronized void replaceNode(String nodeId, Node<C, S> node) {
        if (!nodes.containsKey(nodeId)) {
            throw new GraphException("Cannot replace unknown node: " + nodeId);
        }
        nodes.put(nodeId, node);
    }

    public synchronized void addEdge(Edge<C, S> edge) {
        edgesByFrom.computeIfAbsent(edge.from(), key -> new CopyOnWriteArrayList<>()).add(edge);
    }

    public synchronized void addEdge(String from, String to, BiPredicate<S, C> condition) {
        addEdge(Edge.of(from, to, condition));
    }

    public synchronized void removeEdge(String from, String to) {
        List<Edge<C, S>> edges = edgesByFrom.get(from);
        if (edges != null) {
            edges.removeIf(edge -> edge.to().equals(to));
        }
    }

    public synchronized void markTerminal(String nodeId) {
        if (!nodes.containsKey(nodeId)) {
            throw new GraphException("Unknown terminal node: " + nodeId);
        }
        terminalNodes.add(nodeId);
    }

    public String runId() {
        return runId;
    }

    public static final class Builder<C, S> {

        private final Map<String, Node<C, S>> nodes = new LinkedHashMap<>();
        private final Map<String, List<Edge<C, S>>> edges = new LinkedHashMap<>();
        private final Set<String> terminalNodes = new java.util.LinkedHashSet<>();
        private CheckpointStore<String, S> checkpointStore;
        private String runId = UUID.randomUUID().toString();
        private int maxSteps = 10_000;

        public Builder<C, S> node(Node<C, S> node) {
            nodes.put(node.id(), node);
            return this;
        }

        public Builder<C, S> edge(Edge<C, S> edge) {
            edges.computeIfAbsent(edge.from(), key -> new ArrayList<>()).add(edge);
            return this;
        }

        public Builder<C, S> edge(String from, String to, BiPredicate<S, C> condition) {
            return edge(Edge.of(from, to, condition));
        }

        public Builder<C, S> terminal(String nodeId) {
            terminalNodes.add(nodeId);
            return this;
        }

        public Builder<C, S> checkpointStore(CheckpointStore<String, S> store) {
            this.checkpointStore = store;
            return this;
        }

        public Builder<C, S> runId(String runId) {
            this.runId = runId;
            return this;
        }

        public Builder<C, S> maxSteps(int maxSteps) {
            if (maxSteps <= 0) {
                throw new IllegalArgumentException("maxSteps must be positive");
            }
            this.maxSteps = maxSteps;
            return this;
        }

        public StateGraph<C, S> build() {
            for (Map.Entry<String, List<Edge<C, S>>> entry : edges.entrySet()) {
                if (!nodes.containsKey(entry.getKey())) {
                    throw new GraphException("Edge source not registered: " + entry.getKey());
                }
                for (Edge<C, S> edge : entry.getValue()) {
                    if (!nodes.containsKey(edge.to())) {
                        throw new GraphException("Edge target not registered: " + edge.to());
                    }
                }
            }
            for (String terminal : terminalNodes) {
                if (!nodes.containsKey(terminal)) {
                    throw new GraphException("Terminal node not registered: " + terminal);
                }
            }
            return new StateGraph<>(this);
        }
    }
}
