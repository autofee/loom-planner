package io.github.loom.planner.sdk.api;

import java.util.List;

public interface ToolProvider<C> extends Progressor {

    List<Tool<C>> getTools();
}
