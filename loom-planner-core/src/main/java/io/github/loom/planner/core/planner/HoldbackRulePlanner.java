package io.github.loom.planner.core.planner;

import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.core.support.ConfidenceScorer;
import io.github.loom.planner.core.support.PropellerFactory;
import io.github.loom.planner.sdk.api.PlanTemplateRegistry;
import io.github.loom.planner.sdk.api.Planner;

public class HoldbackRulePlanner<C> extends RuleBasedPlanner<C> {

    public HoldbackRulePlanner(
            PropellerFactory<C> propellerFactory,
            ConfidenceScorer scorer,
            LoomProperties properties
    ) {
        this(propellerFactory, scorer, properties, AbstractPlanner.defaultTemplateRegistry(), null);
    }

    public HoldbackRulePlanner(
            PropellerFactory<C> propellerFactory,
            ConfidenceScorer scorer,
            LoomProperties properties,
            PlanTemplateRegistry<C> templateRegistry
    ) {
        this(propellerFactory, scorer, properties, templateRegistry, null);
    }

    public HoldbackRulePlanner(
            PropellerFactory<C> propellerFactory,
            ConfidenceScorer scorer,
            LoomProperties properties,
            PlanTemplateRegistry<C> templateRegistry,
            Planner<C> planOwner
    ) {
        super(propellerFactory, scorer, properties, templateRegistry, planOwner);
    }
}
