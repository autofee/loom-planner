package io.github.loom.planner.core.planner.tool;

import io.github.loom.planner.sdk.model.ToolInteractionMode;
import io.github.loom.planner.sdk.model.ToolResult;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class LlmTools {

    private LlmTools() {
    }

    private abstract static class LlmTool extends AbstractTool<Map<String, Object>> {
        private final String systemPrompt;

        protected LlmTool(String name, Set<String> tags, String systemPrompt) {
            super(name, tags, tags, ToolInteractionMode.AUTO, 0);
            this.systemPrompt = systemPrompt;
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            LlmAdapter adapter = service(context, "loom.llmAdapter", LlmAdapter.class);
            if (adapter == null) {
                return ToolResult.fail(name(), "LlmAdapter 未配置", 0.0F);
            }
            String prompt = string(context, params, "prompt", "");
            String fullPrompt = systemPrompt + "\n\n" + prompt;
            Map<String, Object> options = new LinkedHashMap<>(params);
            options.put("systemPrompt", systemPrompt);
            String output = adapter.generate(fullPrompt, options);
            return ToolResult.ok(name(), output, Map.of("output", output), 2.0F);
        }
    }

    public static final class LlmTextGenerateTool extends LlmTool {
        public LlmTextGenerateTool() {
            super("llm.text", Set.of("llm", "generate", "text"), "你是一个文本生成助手。");
        }
    }

    public static final class LlmDocumentGenerateTool extends LlmTool {
        public LlmDocumentGenerateTool() {
            super("llm.document", Set.of("llm", "generate", "document"), "你是一个技术文档写作助手，输出结构化 Markdown。");
        }
    }

    public static final class LlmJavaCodeGenerateTool extends LlmTool {
        public LlmJavaCodeGenerateTool() {
            super("llm.java", Set.of("llm", "generate", "java", "code"), "你是 Java 工程专家，只输出可编译的 Java 代码。");
        }
    }

    public static final class LlmPythonCodeGenerateTool extends LlmTool {
        public LlmPythonCodeGenerateTool() {
            super("llm.python", Set.of("llm", "generate", "python", "code"), "你是 Python 工程专家，只输出可运行的 Python 代码。");
        }
    }

    public static final class LlmOutlineGenerateTool extends LlmTool {
        public LlmOutlineGenerateTool() {
            super("llm.outline", Set.of("llm", "generate", "outline"), "你是方案设计助手，输出分层大纲。");
        }
    }
}
