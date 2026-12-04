package io.github.loom.planner.sdk.api;

import java.util.List;

public interface PropellerBuilderProvider<C> extends Progressor {

    List<PropellerBuilder<C>> getBuilders();
}
