package io.github.loom.planner.core.planner.tool;

import java.util.Map;

public interface WebFetchClient {

    String fetch(String url, Map<String, Object> options);
}
