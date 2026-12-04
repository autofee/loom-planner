package io.github.loom.planner.sdk.model;

import io.github.loom.planner.sdk.api.Propeller;

public record PropellerBuildResult<C>(
        boolean buildable,
        Propeller<C> propeller,
        String source,
        String reason
) {

    public static <C> PropellerBuildResult<C> built(Propeller<C> propeller, String source) {
        return new PropellerBuildResult<>(true, propeller, source, "构建成功");
    }

    public static <C> PropellerBuildResult<C> notBuildable(String reason) {
        return new PropellerBuildResult<>(false, null, "NONE", reason);
    }
}
