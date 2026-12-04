package io.github.loom.planner.core.planner.tool;

import io.github.loom.planner.sdk.api.Tool;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class BuiltinToolProviders {

    private BuiltinToolProviders() {
    }

    public static final class FileToolProvider extends AbstractToolProvider {
        public FileToolProvider() {
            super("provider.file", 30, Set.of("file", "filesystem"));
        }

        @Override
        protected List<Tool<Map<String, Object>>> tools() {
            return List.of(
                    new FileTools.FileCreateTool(),
                    new FileTools.FileReadTool(),
                    new FileTools.FileModifyTool(),
                    new FileTools.FileAppendTool(),
                    new FileTools.FileDeleteTool(),
                    new FileTools.FileCopyTool(),
                    new FileTools.FileMoveTool(),
                    new FileTools.FileExistsTool(),
                    new FileTools.FileInfoTool()
            );
        }
    }

    public static final class DirectoryToolProvider extends AbstractToolProvider {
        public DirectoryToolProvider() {
            super("provider.directory", 30, Set.of("directory", "filesystem"));
        }

        @Override
        protected List<Tool<Map<String, Object>>> tools() {
            return List.of(
                    new DirectoryTools.DirectoryCreateTool(),
                    new DirectoryTools.DirectoryListTool(),
                    new DirectoryTools.DirectoryTreeTool(),
                    new DirectoryTools.DirectoryDeleteTool(),
                    new DirectoryTools.DirectorySearchTool()
            );
        }
    }

    public static final class SearchToolProvider extends AbstractToolProvider {
        public SearchToolProvider() {
            super("provider.search", 30, Set.of("search", "code"));
        }

        @Override
        protected List<Tool<Map<String, Object>>> tools() {
            return List.of(
                    new SearchTools.GlobSearchTool(),
                    new SearchTools.GrepSearchTool(),
                    new SearchTools.TextSearchTool()
            );
        }
    }

    public static final class WebToolProvider extends AbstractToolProvider {
        public WebToolProvider() {
            super("provider.web", 30, Set.of("web", "http"));
        }

        @Override
        protected List<Tool<Map<String, Object>>> tools() {
            return List.of(
                    new WebTools.WebSearchTool(),
                    new WebTools.WebFetchTool(),
                    new WebTools.HttpGetTool(),
                    new WebTools.HttpPostTool()
            );
        }
    }

    public static final class LlmToolProvider extends AbstractToolProvider {
        public LlmToolProvider() {
            super("provider.llm", 40, Set.of("llm", "generate"));
        }

        @Override
        protected List<Tool<Map<String, Object>>> tools() {
            return List.of(
                    new LlmTools.LlmTextGenerateTool(),
                    new LlmTools.LlmDocumentGenerateTool(),
                    new LlmTools.LlmJavaCodeGenerateTool(),
                    new LlmTools.LlmPythonCodeGenerateTool(),
                    new LlmTools.LlmOutlineGenerateTool()
            );
        }
    }

    public static final class DatabaseToolProvider extends AbstractToolProvider {
        public DatabaseToolProvider() {
            super("provider.database", 30, Set.of("database", "db", "sql"));
        }

        @Override
        protected List<Tool<Map<String, Object>>> tools() {
            return List.of(
                    new DatabaseTools.DatabaseQueryTool(),
                    new DatabaseTools.DatabaseUpdateTool(),
                    new DatabaseTools.DatabaseSchemaTool()
            );
        }
    }

    public static final class McpToolProvider extends AbstractToolProvider {
        public McpToolProvider() {
            super("provider.mcp", 20, Set.of("mcp"));
        }

        @Override
        protected List<Tool<Map<String, Object>>> tools() {
            return List.of(
                    new McpTools.McpListToolsTool(),
                    new McpTools.McpCallToolTool(),
                    new McpTools.McpReadResourceTool()
            );
        }
    }

    public static final class CodeToolProvider extends AbstractToolProvider {
        public CodeToolProvider() {
            super("provider.code", 30, Set.of("code", "shell"));
        }

        @Override
        protected List<Tool<Map<String, Object>>> tools() {
            return List.of(
                    new CodeTools.ShellCommandTool(),
                    new CodeTools.JavaCompileTool(),
                    new CodeTools.PythonExecuteTool()
            );
        }
    }

    public static final class GitToolProvider extends AbstractToolProvider {
        public GitToolProvider() {
            super("provider.git", 20, Set.of("git", "vcs"));
        }

        @Override
        protected List<Tool<Map<String, Object>>> tools() {
            return List.of(
                    new GitTools.GitStatusTool(),
                    new GitTools.GitDiffTool(),
                    new GitTools.GitLogTool(),
                    new GitTools.GitCommitTool()
            );
        }
    }

    public static final class DocumentToolProvider extends AbstractToolProvider {
        public DocumentToolProvider() {
            super("provider.document", 20, Set.of("document", "csv", "json", "markdown"));
        }

        @Override
        protected List<Tool<Map<String, Object>>> tools() {
            return List.of(
                    new DocumentTools.JsonParseTool(),
                    new DocumentTools.CsvParseTool(),
                    new DocumentTools.MarkdownOutlineTool(),
                    new DocumentTools.TextTemplateTool()
            );
        }
    }

    public static final class TaskToolProvider extends AbstractToolProvider {
        public TaskToolProvider() {
            super("provider.task", 10, Set.of("task", "planning"));
        }

        @Override
        protected List<Tool<Map<String, Object>>> tools() {
            return List.of(
                    new TaskTools.TaskCreateTool(),
                    new TaskTools.TaskListTool(),
                    new TaskTools.TaskUpdateTool()
            );
        }
    }
}
