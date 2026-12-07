package io.github.loom.planner.core.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.loom.planner.core.config.LoomProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class OpenAiCompatibleLLMClient implements LLMClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleLLMClient.class);

    private final LoomProperties properties;
    private final LLMToolRegistry toolRegistry;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient;

    public OpenAiCompatibleLLMClient(LoomProperties properties, LLMToolRegistry toolRegistry) {
        this.properties = properties;
        this.toolRegistry = toolRegistry;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(properties.getLlmTimeoutMs()))
                .build();
    }

    @Override
    public boolean available() {
        return properties.isLlmEnabled() && !apiKey().isBlank();
    }

    @Override
    public String chat(String systemPrompt, String userPrompt, Map<String, Object> context) {
        if (!available()) {
            log.debug("LLM client unavailable: enabled={}, apiKeyPresent={}",
                    properties.isLlmEnabled(), !apiKey().isBlank());
            return "";
        }
        log.info("LLM chat request: baseUrl={}, model={}, tools={}",
                properties.getLlmBaseUrl(), properties.getLlmModel(), toolRegistry.all().size());
        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(message("system", systemPrompt));
        messages.add(message("user", userPrompt));

        JsonNode response = post(messages, true);
        JsonNode message = response.path("choices").path(0).path("message");
        JsonNode toolCalls = message.path("tool_calls");

        if (!toolCalls.isMissingNode() && toolCalls.isArray() && !toolCalls.isEmpty()) {
            messages.add(assistantMessage(message));
            for (JsonNode call : toolCalls) {
                String id = call.path("id").asText();
                JsonNode function = call.path("function");
                String name = function.path("name").asText();
                String arguments = function.path("arguments").asText("{}");
                log.info("LLM tool call: {}", name);
                String result = toolRegistry.invoke(name, context, arguments);
                Map<String, Object> toolMessage = message("tool", result);
                toolMessage.put("tool_call_id", id);
                messages.add(toolMessage);
            }
            response = post(messages, false);
            message = response.path("choices").path(0).path("message");
        }

        JsonNode content = message.path("content");
        return content.isNull() || content.isMissingNode() ? "" : content.asText();
    }

    @Override
    public String chatWithoutTools(String systemPrompt, String userPrompt, Map<String, Object> context) {
        if (!available()) {
            return "";
        }
        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(message("system", systemPrompt));
        messages.add(message("user", userPrompt));
        JsonNode response = post(messages, false);
        JsonNode message = response.path("choices").path(0).path("message");
        JsonNode content = message.path("content");
        return content.isNull() || content.isMissingNode() ? "" : content.asText();
    }

    private JsonNode post(List<Map<String, Object>> messages, boolean includeTools) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", properties.getLlmModel());
            body.put("messages", messages);
            body.put("temperature", properties.getLlmTemperature());
            body.put("max_tokens", properties.getLlmMaxTokens());
            if (includeTools && !toolRegistry.all().isEmpty()) {
                body.put("tools", toolRegistry.definitions());
                body.put("tool_choice", "auto");
            }

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint()))
                    .timeout(Duration.ofMillis(properties.getLlmTimeoutMs()))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("LLM HTTP " + response.statusCode() + ": " + response.body());
            }
            return objectMapper.readTree(response.body());
        } catch (Exception exception) {
            log.warn("LLM request failed: {}", exception.getMessage());
            throw new IllegalStateException("LLM request failed: " + exception.getMessage(), exception);
        }
    }

    @Override
    public String endpoint() {
        String base = properties.getLlmBaseUrl();
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        if (base.endsWith("/chat/completions")) {
            return base;
        }
        return base + "/chat/completions";
    }

    private String apiKey() {
        String value = properties.getLlmApiKey();
        if (value == null || value.isBlank()) {
            value = System.getenv("LLM_API_KEY");
        }
        if (value == null || value.isBlank()) {
            value = System.getenv("OPENAI_API_KEY");
        }
        return value == null ? "" : value;
    }

    private Map<String, Object> message(String role, String content) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("role", role);
        message.put("content", content == null ? "" : content);
        return message;
    }

    private Map<String, Object> assistantMessage(JsonNode source) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("role", "assistant");
        message.put("content", source.path("content").asText(""));
        message.put("tool_calls", objectMapper.convertValue(
                source.path("tool_calls"),
                new com.fasterxml.jackson.core.type.TypeReference<List<Map<String, Object>>>() {
                }
        ));
        return message;
    }
}
