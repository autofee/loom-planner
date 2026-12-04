package io.github.loom.planner.core.support;

import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.model.Plan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DefaultToolRegistry<C> implements io.github.loom.planner.sdk.api.ToolRegistry<C> {

    private static final Pattern TOOL_REFERENCE = Pattern.compile("@([A-Za-z0-9._-]+)");

    private final Map<String, Tool<C>> byName = new ConcurrentHashMap<>();
    private final Map<String, List<Tool<C>>> byTag = new ConcurrentHashMap<>();
    private final Map<String, List<Tool<C>>> byCapability = new ConcurrentHashMap<>();

    @Override
    public void register(Tool<C> tool) {
        if (byName.putIfAbsent(tool.name(), tool) != null) {
            return;
        }
        for (String tag : tool.tags()) {
            byTag.computeIfAbsent(tag, key -> new ArrayList<>()).add(tool);
        }
        for (String capability : tool.capabilities()) {
            byCapability.computeIfAbsent(capability, key -> new ArrayList<>()).add(tool);
        }
    }

    @Override
    public List<Tool<C>> findByTag(String tag) {
        return List.copyOf(byTag.getOrDefault(tag, List.of()));
    }

    @Override
    public List<Tool<C>> findByName(String name) {
        Tool<C> tool = byName.get(name);
        return tool == null ? List.of() : List.of(tool);
    }

    @Override
    public List<Tool<C>> findByCapability(String capability) {
        return List.copyOf(byCapability.getOrDefault(capability, List.of()));
    }

    @Override
    public List<Tool<C>> all() {
        return List.copyOf(byName.values());
    }

    @Override
    public List<Tool<C>> resolve(Plan<C> plan) {
        String text = planText(plan).toLowerCase(Locale.ROOT);
        Set<Tool<C>> matched = new LinkedHashSet<>();

        Matcher matcher = TOOL_REFERENCE.matcher(text);
        while (matcher.find()) {
            matched.addAll(findByName(matcher.group(1)));
        }

        Object explicitNames = plan.request().inputs().get("toolNames");
        if (explicitNames instanceof List<?> names) {
            for (Object name : names) {
                matched.addAll(findByName(String.valueOf(name)));
            }
        }

        for (String tag : byTag.keySet()) {
            if (!tag.isBlank() && text.contains(tag.toLowerCase(Locale.ROOT))) {
                matched.addAll(findByTag(tag));
            }
        }
        for (String capability : byCapability.keySet()) {
            if (!capability.isBlank() && text.contains(capability.toLowerCase(Locale.ROOT))) {
                matched.addAll(findByCapability(capability));
            }
        }

        if (matched.isEmpty()) {
            matched.addAll(findByTag("initial"));
        }

        List<Tool<C>> result = new ArrayList<>(matched);
        result.sort(Comparator.comparingInt(Tool<C>::priority).reversed());
        return result;
    }

    private String planText(Plan<C> plan) {
        StringBuilder text = new StringBuilder();
        text.append(plan.name()).append(' ').append(plan.request().masterGoal()).append(' ');
        for (Object value : plan.request().inputs().values()) {
            if (value != null && !(value instanceof List<?>)) {
                text.append(value).append(' ');
            }
        }
        return text.toString();
    }
}
