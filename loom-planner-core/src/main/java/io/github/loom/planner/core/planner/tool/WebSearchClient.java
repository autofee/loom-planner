package io.github.loom.planner.core.planner.tool;

import java.util.List;
import java.util.Map;

public interface WebSearchClient {

    List<Map<String, Object>> search(String query, Map<String, Object> options);
}
