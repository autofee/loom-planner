package io.github.loom.planner.core.support;

import io.github.loom.planner.sdk.api.PropellerBuilder;
import io.github.loom.planner.sdk.api.PropellerBuilderProvider;
import io.github.loom.planner.sdk.api.PropellerBuilderProviderRegistry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class DefaultPropellerBuilderProviderRegistry<C> implements PropellerBuilderProviderRegistry<C> {

    private final PropellerBuilderRegistry<C> builderRegistry;
    private final List<PropellerBuilderProvider<C>> providers = new ArrayList<>();

    public DefaultPropellerBuilderProviderRegistry(PropellerBuilderRegistry<C> builderRegistry) {
        this.builderRegistry = builderRegistry;
    }

    @Override
    public void register(PropellerBuilderProvider<C> provider) {
        if (provider == null) {
            return;
        }
        providers.add(provider);
        providers.sort(Comparator.comparingInt(PropellerBuilderProvider<C>::priority).reversed());
        for (PropellerBuilder<C> builder : provider.getBuilders()) {
            builderRegistry.register(builder);
        }
    }

    @Override
    public PropellerBuilderProvider<C> findByName(String name) {
        for (PropellerBuilderProvider<C> provider : providers) {
            if (provider.name().equals(name)) {
                return provider;
            }
        }
        return null;
    }

    @Override
    public List<PropellerBuilderProvider<C>> all() {
        return List.copyOf(providers);
    }

    @Override
    public Set<String> allProviderNames() {
        Set<String> names = new LinkedHashSet<>();
        for (PropellerBuilderProvider<C> provider : providers) {
            names.add(provider.name());
        }
        return names;
    }
}
