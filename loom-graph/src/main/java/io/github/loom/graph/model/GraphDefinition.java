package io.github.loom.graph.model;

import io.github.loom.graph.exception.GraphException;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class GraphDefinition {

    public record Node(
            String id,
            String toolName,
            String name,
            String entity,
            Map<String, Object> params,
            boolean terminal
    ) {
        public Node {
            params = params == null ? Map.of() : Map.copyOf(params);
        }

        public static Node of(String id, String toolName) {
            return of(id, toolName, id);
        }

        public static Node of(String id, String toolName, String name) {
            return new Node(id, toolName, name, "unknown", Map.of(), false);
        }

        public Node withEntity(String value) {
            return new Node(id, toolName, name, value, params, terminal);
        }

        public Node withParam(String key, Object value) {
            Map<String, Object> next = new LinkedHashMap<>(params);
            next.put(key, value);
            return new Node(id, toolName, name, entity, next, terminal);
        }

        public Node asTerminal() {
            return new Node(id, toolName, name, entity, params, true);
        }
    }

    public record Edge(String from, String to, int priority) {
        public static Edge of(String from, String to) {
            return new Edge(from, to, 0);
        }

        public static Edge of(String from, String to, int priority) {
            return new Edge(from, to, priority);
        }
    }

    private final String id;
    private final String name;
    private final String entity;
    private final String input;
    private final String output;
    private final String version;
    private final String source;
    private final int priority;
    private final float confidence;
    private final Set<String> goalPatterns;
    private final List<Node> nodes;
    private final List<Edge> edges;
    private final String startNode;

    public GraphDefinition(
            String id,
            String name,
            String entity,
            String input,
            String output,
            String version,
            String source,
            int priority,
            float confidence,
            Set<String> goalPatterns,
            List<Node> nodes,
            List<Edge> edges,
            String startNode
    ) {
        this.id = id;
        this.name = name;
        this.entity = entity == null || entity.isBlank() ? "unknown" : entity;
        this.input = input == null || input.isBlank() ? "context" : input;
        this.output = output == null || output.isBlank() ? "result" : output;
        this.version = version == null || version.isBlank() ? "1.0" : version;
        this.source = source == null || source.isBlank() ? "manual" : source;
        this.priority = priority;
        this.confidence = confidence;
        this.goalPatterns = goalPatterns == null ? Set.of() : Set.copyOf(goalPatterns);
        this.nodes = nodes == null ? List.of() : List.copyOf(nodes);
        this.edges = edges == null ? List.of() : List.copyOf(edges);
        this.startNode = startNode == null || startNode.isBlank()
                ? (this.nodes.isEmpty() ? null : this.nodes.get(0).id())
                : startNode;
        validate();
    }

    public static Builder builder(String id, String name, String entity, String input, String output) {
        return new Builder(id, name, entity, input, output);
    }

    public String id() { return id; }
    public String name() { return name; }
    public String entity() { return entity; }
    public String input() { return input; }
    public String output() { return output; }
    public String version() { return version; }
    public String source() { return source; }
    public int priority() { return priority; }
    public float confidence() { return confidence; }
    public Set<String> goalPatterns() { return goalPatterns; }
    public List<Node> nodes() { return nodes; }
    public List<Edge> edges() { return edges; }
    public String startNode() { return startNode; }

    public boolean matches(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        return goalPatterns.stream()
                .map(pattern -> pattern.toLowerCase(Locale.ROOT))
                .anyMatch(lower::contains);
    }

    public List<Node> topologicalOrder() {
        Map<String, Node> byId = new LinkedHashMap<>();
        for (Node node : nodes) {
            byId.put(node.id(), node);
        }

        Map<String, Integer> indegree = new HashMap<>();
        Map<String, List<String>> adjacency = new HashMap<>();
        for (String nodeId : byId.keySet()) {
            indegree.put(nodeId, 0);
            adjacency.put(nodeId, new ArrayList<>());
        }
        for (Edge edge : edges) {
            indegree.put(edge.to(), indegree.get(edge.to()) + 1);
            adjacency.get(edge.from()).add(edge.to());
        }

        Deque<String> ready = new ArrayDeque<>();
        for (Node node : nodes) {
            if (indegree.get(node.id()) == 0) {
                ready.add(node.id());
            }
        }

        List<Node> ordered = new ArrayList<>();
        while (!ready.isEmpty()) {
            String current = ready.removeFirst();
            ordered.add(byId.get(current));
            for (String next : adjacency.get(current)) {
                int remaining = indegree.get(next) - 1;
                indegree.put(next, remaining);
                if (remaining == 0) {
                    ready.add(next);
                }
            }
        }

        if (ordered.size() != nodes.size()) {
            throw new GraphException("GraphDefinition contains a cycle: " + id);
        }
        return List.copyOf(ordered);
    }

    public void validate() {
        if (id == null || id.isBlank()) {
            throw new GraphException("GraphDefinition id must not be blank");
        }
        if (nodes.isEmpty()) {
            throw new GraphException("GraphDefinition must contain at least one node: " + id);
        }

        Set<String> ids = new LinkedHashSet<>();
        for (Node node : nodes) {
            if (node.id() == null || node.id().isBlank()) {
                throw new GraphException("GraphDefinition node id must not be blank: " + id);
            }
            if (node.toolName() == null || node.toolName().isBlank()) {
                throw new GraphException("GraphDefinition node toolName must not be blank: " + node.id());
            }
            if (!ids.add(node.id())) {
                throw new GraphException("Duplicate graph node id: " + node.id());
            }
        }

        for (Edge edge : edges) {
            if (!ids.contains(edge.from()) || !ids.contains(edge.to())) {
                throw new GraphException("GraphDefinition edge points to unknown node: "
                        + edge.from() + " -> " + edge.to());
            }
        }
        if (startNode == null || !ids.contains(startNode)) {
            throw new GraphException("GraphDefinition start node not registered: " + startNode);
        }
        boolean hasTerminal = nodes.stream().anyMatch(Node::terminal);
        if (!hasTerminal) {
            throw new GraphException("GraphDefinition must contain at least one terminal node: " + id);
        }
        topologicalOrder();
    }

    public static final class Builder {
        private final String id;
        private final String name;
        private final String entity;
        private final String input;
        private final String output;
        private String version = "1.0";
        private String source = "manual";
        private int priority;
        private float confidence = 0.8F;
        private final Set<String> goalPatterns = new LinkedHashSet<>();
        private final List<Node> nodes = new ArrayList<>();
        private final List<Edge> edges = new ArrayList<>();
        private String startNode;

        private Builder(String id, String name, String entity, String input, String output) {
            this.id = id;
            this.name = name;
            this.entity = entity;
            this.input = input;
            this.output = output;
        }

        public Builder version(String value) {
            this.version = value;
            return this;
        }

        public Builder source(String value) {
            this.source = value;
            return this;
        }

        public Builder priority(int value) {
            this.priority = value;
            return this;
        }

        public Builder confidence(float value) {
            this.confidence = value;
            return this;
        }

        public Builder goalPattern(String value) {
            if (value != null && !value.isBlank()) {
                this.goalPatterns.add(value);
            }
            return this;
        }

        public Builder goalPatterns(Set<String> values) {
            if (values != null) {
                this.goalPatterns.addAll(values);
            }
            return this;
        }

        public Builder node(Node node) {
            this.nodes.add(node);
            return this;
        }

        public Builder edge(String from, String to) {
            this.edges.add(Edge.of(from, to));
            return this;
        }

        public Builder edge(String from, String to, int priority) {
            this.edges.add(Edge.of(from, to, priority));
            return this;
        }

        public Builder startNode(String value) {
            this.startNode = value;
            return this;
        }

        public GraphDefinition build() {
            return new GraphDefinition(
                    id, name, entity, input, output, version, source, priority, confidence,
                    goalPatterns, nodes, edges, startNode
            );
        }
    }
}
