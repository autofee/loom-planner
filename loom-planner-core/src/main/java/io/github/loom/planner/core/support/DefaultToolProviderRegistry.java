package io.github.loom.planner.core.support;

import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.api.ToolProvider;
import io.github.loom.planner.sdk.api.ToolProviderRegistry;
import io.github.loom.planner.sdk.api.ToolRegistry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class DefaultToolProviderRegistry<C> implements ToolProviderRegistry<C> {

    private final ToolRegistry<C> toolRegistry;
    private final List<ToolProvider<C>> providers = new ArrayList<>();

    public DefaultToolProviderRegistry(ToolRegistry<C> toolRegistry) {
        this.toolRegistry = toolRegistry;
    }

    @Override
    public void register(ToolProvider<C> provider) {
        if (provider == null) {
            return;
        }
        providers.add(provider);
        providers.sort(Comparator.comparingInt(ToolProvider<C>::priority).reversed());
        for (Tool<C> tool : provider.getTools()) {
            toolRegistry.register(tool);
        }
    }

    @Override
    public ToolProvider<C> findByName(String name) {
        for (ToolProvider<C> provider : providers) {
            if (provider.name().equals(name)) {
                return provider;
            }
        }
        return null;
    }

    @Override
    public List<ToolProvider<C>> all() {
        return List.copyOf(providers);
    }

    @Override
    public Set<String> allProviderNames() {
        Set<String> names = new LinkedHashSet<>();
        for (ToolProvider<C> provider : providers) {
            names.add(provider.name());
        }
        return names;
    }
}
