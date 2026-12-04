package io.github.loom.planner.core.planner.builder;

import io.github.loom.planner.sdk.model.ToolExecutionMode;

import java.util.List;
import java.util.Set;

public final class BuiltinPropellerBuilders {

    private BuiltinPropellerBuilders() {
    }

    public static final class FilePropellerBuilder extends AbstractPropellerBuilder {
        public FilePropellerBuilder() {
            super(
                    "propeller.file",
                    30,
                    Set.of("file", "filesystem", "文件", "创建文件", "删除文件", "修改文件"),
                    Set.of("file", "filesystem"),
                    Set.of("file.create", "file.delete", "file.modify"),
                    Set.of("file", "filesystem"),
                    Set.of("file"),
                    List.of("file.create", "file.read", "file.modify", "file.append",
                            "file.delete", "file.copy", "file.move", "file.exists", "file.info"),
                    ToolExecutionMode.FIRST_SUCCESS
            );
        }
    }

    public static final class DirectoryPropellerBuilder extends AbstractPropellerBuilder {
        public DirectoryPropellerBuilder() {
            super(
                    "propeller.directory",
                    30,
                    Set.of("directory", "目录", "文件夹", "列出目录"),
                    Set.of("directory", "filesystem"),
                    Set.of("directory.create", "directory.list", "directory.delete"),
                    Set.of("directory", "filesystem"),
                    Set.of("directory"),
                    List.of("directory.create", "directory.list", "directory.tree",
                            "directory.delete", "directory.search"),
                    ToolExecutionMode.FIRST_SUCCESS
            );
        }
    }

    public static final class WebPropellerBuilder extends AbstractPropellerBuilder {
        public WebPropellerBuilder() {
            super(
                    "propeller.web",
                    30,
                    Set.of("web", "search", "网页", "搜索", "http", "fetch"),
                    Set.of("web_search", "web_fetch", "http_get", "http_post"),
                    Set.of("web.search", "web.fetch", "http.get", "http.post"),
                    Set.of("web", "search", "http"),
                    Set.of("web_search", "web_fetch", "http_get", "http_post"),
                    List.of("web.search", "web.fetch", "http.get", "http.post"),
                    ToolExecutionMode.FIRST_SUCCESS
            );
        }
    }

    public static final class LlmPropellerBuilder extends AbstractPropellerBuilder {
        public LlmPropellerBuilder() {
            super(
                    "propeller.llm",
                    40,
                    Set.of("llm", "generate", "生成", "文档", "java", "python", "大纲", "代码"),
                    Set.of("llm", "generate", "document", "java", "python", "outline"),
                    Set.of("llm.document", "llm.java", "llm.python", "llm.outline"),
                    Set.of("llm", "generate"),
                    Set.of("llm", "generate", "document", "java", "python", "outline"),
                    List.of("llm.text", "llm.document", "llm.java", "llm.python", "llm.outline"),
                    ToolExecutionMode.FIRST_SUCCESS
            );
        }
    }

    public static final class DatabasePropellerBuilder extends AbstractPropellerBuilder {
        public DatabasePropellerBuilder() {
            super(
                    "propeller.database",
                    30,
                    Set.of("database", "db", "sql", "数据库", "查询"),
                    Set.of("database", "sql"),
                    Set.of("db.query", "db.update", "db.schema"),
                    Set.of("database", "db", "sql"),
                    Set.of("database", "sql"),
                    List.of("db.query", "db.update", "db.schema"),
                    ToolExecutionMode.FIRST_SUCCESS
            );
        }
    }

    public static final class McpPropellerBuilder extends AbstractPropellerBuilder {
        public McpPropellerBuilder() {
            super(
                    "propeller.mcp",
                    20,
                    Set.of("mcp", "资源", "工具调用", "外部工具"),
                    Set.of("mcp"),
                    Set.of("mcp.listTools", "mcp.callTool", "mcp.readResource"),
                    Set.of("mcp"),
                    Set.of("mcp"),
                    List.of("mcp.listTools", "mcp.callTool", "mcp.readResource"),
                    ToolExecutionMode.FIRST_SUCCESS
            );
        }
    }

    public static final class CodePropellerBuilder extends AbstractPropellerBuilder {
        public CodePropellerBuilder() {
            super(
                    "propeller.code",
                    30,
                    Set.of("code", "shell", "command", "编译", "执行", "代码"),
                    Set.of("code", "shell", "java", "python"),
                    Set.of("code.shell", "code.javaCompile", "code.python"),
                    Set.of("code", "shell", "command"),
                    Set.of("code", "java", "python", "compile", "execute"),
                    List.of("code.shell", "code.javaCompile", "code.python"),
                    ToolExecutionMode.FIRST_SUCCESS
            );
        }
    }

    public static final class GitPropellerBuilder extends AbstractPropellerBuilder {
        public GitPropellerBuilder() {
            super(
                    "propeller.git",
                    20,
                    Set.of("git", "vcs", "提交", "仓库", "分支"),
                    Set.of("git", "vcs"),
                    Set.of("git.status", "git.diff", "git.log", "git.commit"),
                    Set.of("git", "vcs"),
                    Set.of("git", "vcs"),
                    List.of("git.status", "git.diff", "git.log", "git.commit"),
                    ToolExecutionMode.FIRST_SUCCESS
            );
        }
    }

    public static final class DocumentPropellerBuilder extends AbstractPropellerBuilder {
        public DocumentPropellerBuilder() {
            super(
                    "propeller.document",
                    20,
                    Set.of("document", "csv", "json", "markdown", "文档", "表格"),
                    Set.of("document", "csv", "json", "markdown"),
                    Set.of("document.jsonParse", "document.csvParse", "document.markdownOutline"),
                    Set.of("document"),
                    Set.of("document", "csv", "json", "markdown", "outline", "template"),
                    List.of("document.jsonParse", "document.csvParse", "document.markdownOutline", "document.textTemplate"),
                    ToolExecutionMode.FIRST_SUCCESS
            );
        }
    }

    public static final class TaskPropellerBuilder extends AbstractPropellerBuilder {
        public TaskPropellerBuilder() {
            super(
                    "propeller.task",
                    10,
                    Set.of("task", "planning", "任务", "待办"),
                    Set.of("planning"),
                    Set.of("task.create", "task.list", "task.update"),
                    Set.of("task", "planning"),
                    Set.of("task", "planning"),
                    List.of("task.create", "task.list", "task.update"),
                    ToolExecutionMode.SEQUENCE
            );
        }
    }
}
