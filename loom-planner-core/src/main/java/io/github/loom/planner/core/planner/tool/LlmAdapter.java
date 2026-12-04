package io.github.loom.planner.core.planner.tool;

import java.util.Map;

public interface LlmAdapter {

    String generate(String prompt, Map<String, Object> options);
}
