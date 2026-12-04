package io.github.loom.planner.core.engine;

import io.github.loom.planner.sdk.api.TraceListener;
import io.github.loom.planner.sdk.model.TraceEvent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class TraceSupport {

    private TraceSupport() {
    }

    static void emit(
            String runId,
            List<TraceEvent> trace,
            List<TraceListener> listeners,
            String type,
            String message,
            Map<String, Object> details
    ) {
        Map<String, Object> enriched = new LinkedHashMap<>(details);
        enriched.put("runId", runId);
        TraceEvent event = TraceEvent.of(type, message, enriched);
        trace.add(event);
        for (TraceListener listener : listeners) {
            listener.onEvent(event);
        }
    }
}
