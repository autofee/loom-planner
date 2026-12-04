package io.github.loom.planner.sdk.api;

import io.github.loom.planner.sdk.model.TraceEvent;

@FunctionalInterface
public interface TraceListener {

    void onEvent(TraceEvent event);
}
