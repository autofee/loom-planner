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

    private boolean llmEnabled = false;
    private String llmApiKey = "";
    private String llmBaseUrl = "https://api.openai.com/v1";
    private String llmModel = "gpt-4o-mini";
    private int llmTimeoutMs = 30_000;
    private float llmTemperature = 0.2F;
    private int llmMaxTokens = 4096;
    private String llmConfig = "classpath:llm.yml";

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

    public boolean isLlmEnabled() { return llmEnabled; }
    public void setLlmEnabled(boolean value) { llmEnabled = value; }

    public String getLlmApiKey() { return llmApiKey; }
    public void setLlmApiKey(String value) { llmApiKey = value == null ? "" : value; }

    public String getLlmBaseUrl() { return llmBaseUrl; }
    public void setLlmBaseUrl(String value) {
        llmBaseUrl = value == null || value.isBlank() ? "https://api.openai.com/v1" : value;
    }

    public String getLlmModel() { return llmModel; }
    public void setLlmModel(String value) {
        llmModel = value == null || value.isBlank() ? "gpt-4o-mini" : value;
    }

    public int getLlmTimeoutMs() { return llmTimeoutMs; }
    public void setLlmTimeoutMs(int value) { llmTimeoutMs = Math.max(1000, value); }

    public float getLlmTemperature() { return llmTemperature; }
    public void setLlmTemperature(float value) { llmTemperature = value; }

    public int getLlmMaxTokens() { return llmMaxTokens; }
    public void setLlmMaxTokens(int value) { llmMaxTokens = Math.max(1, value); }

    public String getLlmConfig() { return llmConfig; }
    public void setLlmConfig(String value) {
        llmConfig = value == null || value.isBlank() ? "classpath:llm.yml" : value;
    }
}
