package io.github.loom.planner.core.planner.tool;

import io.github.loom.planner.sdk.model.ToolInteractionMode;
import io.github.loom.planner.sdk.model.ToolResult;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TaskTools {

    private TaskTools() {
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> tasks(Map<String, Object> context) {
        Object raw = context.get("loom.tasks");
        if (!(raw instanceof List<?> list)) {
            List<Map<String, Object>> created = new ArrayList<>();
            context.put("loom.tasks", created);
            return created;
        }
        return (List<Map<String, Object>>) raw;
    }

    public static final class TaskCreateTool extends AbstractTool<Map<String, Object>> {
        public TaskCreateTool() {
            super("task.create", Set.of("task", "planning", "create"),
                    Set.of("task_create"), ToolInteractionMode.AUTO, 0);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            Map<String, Object> task = new LinkedHashMap<>();
            task.put("id", String.valueOf(System.currentTimeMillis()));
            task.put("title", string(context, params, "title", ""));
            task.put("status", "TODO");
            tasks(context).add(task);
            return ToolResult.ok(name(), task, Map.of("task", task), 0.2F);
        }
    }

    public static final class TaskListTool extends AbstractTool<Map<String, Object>> {
        public TaskListTool() {
            super("task.list", Set.of("task", "planning", "read"),
                    Set.of("task_list"), ToolInteractionMode.AUTO, 0);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            List<Map<String, Object>> all = List.copyOf(tasks(context));
            return ToolResult.ok(name(), all, Map.of("tasks", all), 0.2F);
        }
    }

    public static final class TaskUpdateTool extends AbstractTool<Map<String, Object>> {
        public TaskUpdateTool() {
            super("task.update", Set.of("task", "planning", "write"),
                    Set.of("task_update"), ToolInteractionMode.AUTO, 0);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            String id = string(context, params, "id", "");
            String status = string(context, params, "status", "DONE");
            for (Map<String, Object> task : tasks(context)) {
                if (id.equals(String.valueOf(task.get("id")))) {
                    task.put("status", status);
                    return ToolResult.ok(name(), task, Map.of("task", task), 0.2F);
                }
            }
            return ToolResult.fail(name(), "task not found: " + id, 0.0F);
        }
    }
}
