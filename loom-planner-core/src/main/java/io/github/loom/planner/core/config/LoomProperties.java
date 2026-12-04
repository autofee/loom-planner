package io.github.loom.planner.core.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "loom.planner")
public class LoomProperties {

    private int maxDepth = 5;
    private int topK = 3;
    private float minCandidateConfidence = 0.35F;
    private float deviationTolerance = 0.6F;
    private float maxCost = 100.0F;
    private long maxElapsedMs = 300_000L;
    private int maxFailureCount = 5;
    private int pendingPlanInitDepth = 0;
    private int pendingPlanInitCount = 2;
    private int toolMaxAttempts = 3;
    private int maxBuildAttempts = 2;
    private boolean checkpointEnabled = true;

    public int getMaxDepth() { return maxDepth; }
    public void setMaxDepth(int maxDepth) { this.maxDepth = maxDepth; }

    public int getTopK() { return topK; }
    public void setTopK(int topK) { this.topK = topK; }

    public float getMinCandidateConfidence() { return minCandidateConfidence; }
    public void setMinCandidateConfidence(float value) { this.minCandidateConfidence = value; }

    public float getDeviationTolerance() { return deviationTolerance; }
    public void setDeviationTolerance(float value) { this.deviationTolerance = value; }

    public float getMaxCost() { return maxCost; }
    public void setMaxCost(float maxCost) { this.maxCost = maxCost; }

    public long getMaxElapsedMs() { return maxElapsedMs; }
    public void setMaxElapsedMs(long maxElapsedMs) { this.maxElapsedMs = maxElapsedMs; }

    public int getMaxFailureCount() { return maxFailureCount; }
    public void setMaxFailureCount(int value) { this.maxFailureCount = value; }

    public int getPendingPlanInitDepth() { return pendingPlanInitDepth; }
    public void setPendingPlanInitDepth(int value) {
        if (value < 0 || value > 3) {
            throw new IllegalArgumentException("pendingPlanInitDepth must be between 0 and 3");
        }
        this.pendingPlanInitDepth = value;
    }

    public int getPendingPlanInitCount() { return pendingPlanInitCount; }
    public void setPendingPlanInitCount(int value) {
        if (value < 0) {
            throw new IllegalArgumentException("pendingPlanInitCount must not be negative");
        }
        this.pendingPlanInitCount = value;
    }

    public int getToolMaxAttempts() { return toolMaxAttempts; }
    public void setToolMaxAttempts(int value) {
        this.toolMaxAttempts = Math.max(1, value);
    }

    public int getMaxBuildAttempts() { return maxBuildAttempts; }
    public void setMaxBuildAttempts(int value) {
        this.maxBuildAttempts = Math.max(0, value);
    }

    public boolean isCheckpointEnabled() { return checkpointEnabled; }
    public void setCheckpointEnabled(boolean value) { this.checkpointEnabled = value; }
}
