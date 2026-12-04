package io.github.loom.planner.core.support;

import io.github.loom.planner.sdk.api.PropellerBuilder;
import io.github.loom.planner.sdk.model.Plan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class PropellerBuilderRegistry<C> {

    private final Map<String, PropellerBuilder<C>> byName = new ConcurrentHashMap<>();
    private final List<PropellerBuilder<C>> ordered = new ArrayList<>();

    public void register(PropellerBuilder<C> builder) {
        if (byName.putIfAbsent(builder.name(), builder) != null) {
            return;
        }
        ordered.add(builder);
        ordered.sort(Comparator.comparingInt(PropellerBuilder<C>::priority).reversed());
    }

    public PropellerBuilder<C> findMatching(Plan<C> plan) {
        for (PropellerBuilder<C> builder : ordered) {
            if (builder.matches(plan)) {
                return builder;
            }
        }
        return null;
    }

    public List<PropellerBuilder<C>> all() {
        return List.copyOf(ordered);
    }
}
