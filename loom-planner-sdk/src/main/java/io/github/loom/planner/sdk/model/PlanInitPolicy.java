package io.github.loom.planner.sdk.model;

public final class PlanInitPolicy {

    private final int depth;
    private final int count;

    public PlanInitPolicy(int depth, int count) {
        if (depth < 0 || depth > 3) {
            throw new IllegalArgumentException("pending plan init depth must be between 0 and 3");
        }
        if (count < 0) {
            throw new IllegalArgumentException("pending plan init count must not be negative");
        }
        this.depth = depth;
        this.count = count;
    }

    public static PlanInitPolicy none() {
        return new PlanInitPolicy(0, 0);
    }

    public static PlanInitPolicy of(int depth, int count) {
        return new PlanInitPolicy(depth, count);
    }

    public int depth() {
        return depth;
    }

    public int count() {
        return count;
    }
}
