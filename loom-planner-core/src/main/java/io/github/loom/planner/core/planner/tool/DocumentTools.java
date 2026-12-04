package io.github.loom.planner.core.planner.tool;

import io.github.loom.planner.sdk.model.ToolInteractionMode;
import io.github.loom.planner.sdk.model.ToolResult;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class DocumentTools {

    private DocumentTools() {
    }

    public static final class JsonParseTool extends AbstractTool<Map<String, Object>> {
        public JsonParseTool() {
            super("document.jsonParse", Set.of("document", "json", "parse"),
                    Set.of("json_parse"), ToolInteractionMode.AUTO, 0);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            String json = string(context, params, "json", "");
            if (json.isBlank()) {
                return ToolResult.fail(name(), "json is empty", 0.0F);
            }
            boolean looksValid = json.trim().startsWith("{") && json.trim().endsWith("}")
                    || json.trim().startsWith("[") && json.trim().endsWith("]");
            return looksValid
                    ? ToolResult.ok(name(), "JSON 格式基本合法", Map.of("length", json.length()), 0.2F)
                    : ToolResult.fail(name(), "JSON 格式不合法", 0.0F);
        }
    }

    public static final class CsvParseTool extends AbstractTool<Map<String, Object>> {
        public CsvParseTool() {
            super("document.csvParse", Set.of("document", "csv", "parse"),
                    Set.of("csv_parse"), ToolInteractionMode.AUTO, 0);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            String csv = string(context, params, "csv", "");
            String delimiter = string(context, params, "delimiter", ",");
            String[] lines = csv.split("\\R");
            List<Map<String, Object>> rows = new ArrayList<>();
            if (lines.length > 0) {
                String[] headers = lines[0].split(delimiter);
                for (int i = 1; i < lines.length; i++) {
                    String[] cells = lines[i].split(delimiter, -1);
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int j = 0; j < headers.length && j < cells.length; j++) {
                        row.put(headers[j], cells[j]);
                    }
                    rows.add(row);
                }
            }
            return ToolResult.ok(name(), rows, Map.of("rows", rows), 0.5F);
        }
    }

    public static final class MarkdownOutlineTool extends AbstractTool<Map<String, Object>> {
        public MarkdownOutlineTool() {
            super("document.markdownOutline", Set.of("document", "markdown", "outline"),
                    Set.of("markdown_outline"), ToolInteractionMode.AUTO, 0);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            String markdown = string(context, params, "markdown", "");
            List<String> outline = new ArrayList<>();
            for (String line : markdown.split("\\R")) {
                if (line.startsWith("#")) {
                    outline.add(line);
                }
            }
            return ToolResult.ok(name(), outline, Map.of("outline", outline), 0.2F);
        }
    }

    public static final class TextTemplateTool extends AbstractTool<Map<String, Object>> {
        public TextTemplateTool() {
            super("document.textTemplate", Set.of("document", "template", "text"),
                    Set.of("text_template"), ToolInteractionMode.AUTO, 0);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            String template = string(context, params, "template", "");
            String result = template;
            for (Map.Entry<String, Object> entry : params.entrySet()) {
                result = result.replace("${" + entry.getKey() + "}", String.valueOf(entry.getValue()));
            }
            return ToolResult.ok(name(), result, Map.of("result", result), 0.2F);
        }
    }
}
