package io.github.loom.planner.core.planner.tool;

import java.util.List;
import java.util.Map;

public interface DatabaseAdapter {

    List<Map<String, Object>> query(String sql, Map<String, Object> params);

    int update(String sql, Map<String, Object> params);

    List<Map<String, Object>> schema(Map<String, Object> params);
}
