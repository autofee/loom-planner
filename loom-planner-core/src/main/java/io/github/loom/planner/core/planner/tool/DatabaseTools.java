package io.github.loom.planner.core.planner.tool;

import io.github.loom.planner.sdk.model.ToolInteractionMode;
import io.github.loom.planner.sdk.model.ToolResult;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class DatabaseTools {

    private DatabaseTools() {
    }

    private abstract static class DbTool extends AbstractTool<Map<String, Object>> {
        protected DbTool(String name, Set<String> tags, ToolInteractionMode mode) {
            super(name, tags, tags, mode, 0);
        }

        protected DatabaseAdapter adapter(Map<String, Object> context) {
            return service(context, "loom.databaseAdapter", DatabaseAdapter.class);
        }
    }

    public static final class DatabaseQueryTool extends DbTool {
        public DatabaseQueryTool() {
            super("db.query", Set.of("database", "db", "sql", "read"), ToolInteractionMode.AUTO);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            DatabaseAdapter adapter = adapter(context);
            if (adapter == null) {
                return ToolResult.fail(name(), "DatabaseAdapter 未配置", 0.0F);
            }
            String sql = string(context, params, "sql", "");
            List<Map<String, Object>> rows = adapter.query(sql, params);
            return ToolResult.ok(name(), rows, Map.of("rows", rows), 1.0F);
        }
    }

    public static final class DatabaseUpdateTool extends DbTool {
        public DatabaseUpdateTool() {
            super("db.update", Set.of("database", "db", "sql", "write"), ToolInteractionMode.HUMAN_APPROVAL);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            DatabaseAdapter adapter = adapter(context);
            if (adapter == null) {
                return ToolResult.fail(name(), "DatabaseAdapter 未配置", 0.0F);
            }
            String sql = string(context, params, "sql", "");
            int affected = adapter.update(sql, params);
            return ToolResult.ok(name(), affected, Map.of("affected", affected), 1.5F);
        }
    }

    public static final class DatabaseSchemaTool extends DbTool {
        public DatabaseSchemaTool() {
            super("db.schema", Set.of("database", "db", "schema", "read"), ToolInteractionMode.AUTO);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            DatabaseAdapter adapter = adapter(context);
            if (adapter == null) {
                return ToolResult.fail(name(), "DatabaseAdapter 未配置", 0.0F);
            }
            List<Map<String, Object>> schema = adapter.schema(params);
            return ToolResult.ok(name(), schema, Map.of("schema", schema), 0.8F);
        }
    }
}
