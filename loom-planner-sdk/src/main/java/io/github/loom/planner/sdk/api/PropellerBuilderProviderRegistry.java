package io.github.loom.planner.sdk.api;

import java.util.List;
import java.util.Set;

public interface PropellerBuilderProviderRegistry<C> {

    void register(PropellerBuilderProvider<C> provider);

    PropellerBuilderProvider<C> findByName(String name);

    List<PropellerBuilderProvider<C>> all();

    Set<String> allProviderNames();
}
