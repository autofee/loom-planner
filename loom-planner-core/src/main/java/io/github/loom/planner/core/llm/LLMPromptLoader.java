package io.github.loom.planner.core.llm;

import io.github.loom.planner.core.config.LoomProperties;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public class LLMPromptLoader {

    private static final Map<String, String> DEFAULTS = Map.of(
            "plan.system", "你是 Loom 规划器。请输出 JSON，包含 taskRelation 和 tasks 数组。不要输出解释。",
            "plan.intent.system", "你是 Loom 意图提取器。请输出 JSON，只包含 intents 数组。不要输出解释。",
            "plan.decision.system", "你是 Loom 决策器。请输出 JSON，只包含 action、reason、targetPlanId、anchorId。不要输出解释。",
            "builder.system", "你是 Loom 工具箱构建器。请根据目标从给定工具中选择最合适的工具名，输出 JSON：{\"tools\":[\"tool-name\"]}。",
            "template.system", "你是 Loom 模板生成器。请把目标拆成稳定的子目标，输出 JSON：{\"tasks\":[{\"name\":\"...\",\"goal\":\"...\"}]}。",
            "tool.system", "你是 Loom 工具调用助手。请从工具列表中选择合适工具并调用，最后给出简洁结论。"
    );

    private final LoomProperties properties;
    private final Map<String, String> prompts = new LinkedHashMap<>();

    public LLMPromptLoader(LoomProperties properties) {
        this.properties = properties;
        load();
    }

    public String system(String key) {
        return prompts.getOrDefault(key, DEFAULTS.getOrDefault(key, "你是 Loom 智能助手。"));
    }

    public Set<String> keys() {
        Set<String> keys = new LinkedHashSet<>(DEFAULTS.keySet());
        keys.addAll(prompts.keySet());
        return Set.copyOf(keys);
    }

    @SuppressWarnings("unchecked")
    private void load() {
        try {
            Object root = null;
            String location = properties.getLlmConfig();
            if (location.startsWith("classpath:")) {
                String path = location.substring("classpath:".length());
                try (InputStream input = LLMPromptLoader.class.getClassLoader().getResourceAsStream(path)) {
                    if (input != null) {
                        root = new Yaml().load(input);
                    }
                }
            } else if (location.startsWith("file:")) {
                Path path = Path.of(location.substring("file:".length()));
                if (Files.exists(path)) {
                    try (InputStream input = Files.newInputStream(path)) {
                        root = new Yaml().load(input);
                    }
                }
            } else {
                Path path = Path.of(location);
                if (Files.exists(path)) {
                    try (InputStream input = Files.newInputStream(path)) {
                        root = new Yaml().load(input);
                    }
                }
            }

            if (root instanceof Map<?, ?> rootMap) {
                Object llm = rootMap.get("llm");
                Object promptSection = llm instanceof Map<?, ?> llmMap ? llmMap.get("prompts") : null;
                if (promptSection instanceof Map<?, ?> promptMap) {
                    flatten("", promptMap, prompts);
                }
            }
        } catch (Exception ignored) {
            // 配置不可读时使用内置默认提示词
        }
    }

    @SuppressWarnings("unchecked")
    private void flatten(String prefix, Map<?, ?> source, Map<String, String> target) {
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            String key = prefix.isEmpty() ? String.valueOf(entry.getKey()) : prefix + "." + entry.getKey();
            if (entry.getValue() instanceof Map<?, ?> nested) {
                flatten(key, nested, target);
            } else if (entry.getValue() != null) {
                target.put(key, String.valueOf(entry.getValue()).trim());
            }
        }
    }
}
