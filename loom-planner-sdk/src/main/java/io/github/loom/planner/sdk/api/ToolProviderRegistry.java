package io.github.loom.planner.sdk.api;

import java.util.List;
import java.util.Set;

public interface ToolProviderRegistry<C> {

    void register(ToolProvider<C> provider);

    ToolProvider<C> findByName(String name);

    List<ToolProvider<C>> all();

    Set<String> allProviderNames();
}
