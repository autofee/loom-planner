package io.github.loom.planner.core.planner.tool;

import io.github.loom.planner.sdk.model.ToolInteractionMode;
import io.github.loom.planner.sdk.model.ToolResult;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

public final class WebTools {

    private WebTools() {
    }

    public static final class WebSearchTool extends AbstractTool<Map<String, Object>> {
        public WebSearchTool() {
            super("web.search", Set.of("web", "search", "web_search"),
                    Set.of("web_search"), ToolInteractionMode.AUTO, 0);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            WebSearchClient client = service(context, "loom.webSearchClient", WebSearchClient.class);
            if (client == null) {
                return ToolResult.fail(name(), "WebSearchClient 未配置", 0.0F);
            }
            String query = string(context, params, "query", "");
            Object result = client.search(query, params);
            return ToolResult.ok(name(), result, Map.of("query", query), 1.0F);
        }
    }

    public static final class WebFetchTool extends AbstractTool<Map<String, Object>> {
        public WebFetchTool() {
            super("web.fetch", Set.of("web", "fetch", "web_fetch"),
                    Set.of("web_fetch"), ToolInteractionMode.AUTO, 0);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            WebFetchClient client = service(context, "loom.webFetchClient", WebFetchClient.class);
            if (client == null) {
                return ToolResult.fail(name(), "WebFetchClient 未配置", 0.0F);
            }
            String url = string(context, params, "url", "");
            String content = client.fetch(url, params);
            return ToolResult.ok(name(), content, Map.of("url", url), 1.0F);
        }
    }

    public static final class HttpGetTool extends AbstractTool<Map<String, Object>> {
        public HttpGetTool() {
            super("http.get", Set.of("web", "http", "api"), Set.of("http_get"), ToolInteractionMode.AUTO, 0);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                String url = string(context, params, "url", "");
                HttpClient client = HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(10)).build();
                HttpRequest request = HttpRequest.newBuilder(URI.create(url)).GET().timeout(Duration.ofSeconds(30)).build();
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                return ToolResult.ok(name(), response.body(),
                        Map.of("status", response.statusCode(), "url", url), 1.0F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }

    public static final class HttpPostTool extends AbstractTool<Map<String, Object>> {
        public HttpPostTool() {
            super("http.post", Set.of("web", "http", "api"), Set.of("http_post"),
                    ToolInteractionMode.HUMAN_APPROVAL, 0);
        }

        @Override
        public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
            try {
                String url = string(context, params, "url", "");
                String body = string(context, params, "body", "");
                HttpClient client = HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(10)).build();
                HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .timeout(Duration.ofSeconds(30)).build();
                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                return ToolResult.ok(name(), response.body(),
                        Map.of("status", response.statusCode(), "url", url), 1.0F);
            } catch (Exception e) {
                return ToolResult.fail(name(), e.getMessage(), 0.0F);
            }
        }
    }
}
