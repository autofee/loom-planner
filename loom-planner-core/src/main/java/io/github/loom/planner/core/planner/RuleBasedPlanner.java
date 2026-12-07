package io.github.loom.planner.core.planner;

import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.core.support.ConfidenceScorer;
import io.github.loom.planner.core.support.PropellerFactory;
import io.github.loom.planner.sdk.api.PlanTemplateRegistry;
import io.github.loom.planner.sdk.api.Planner;

public class RuleBasedPlanner<C> extends AbstractPlanner<C> {

    public static final String RESET_KEY = AbstractPlanner.RESET_KEY;
    public static final String SWITCH_PLAN_KEY = AbstractPlanner.SWITCH_PLAN_KEY;
    public static final String ROLLBACK_ANCHOR_KEY = AbstractPlanner.ROLLBACK_ANCHOR_KEY;

    public RuleBasedPlanner(
            PropellerFactory<C> propellerFactory,
            ConfidenceScorer scorer,
            LoomProperties properties
    ) {
        this(propellerFactory, scorer, properties, AbstractPlanner.defaultTemplateRegistry(), null);
    }

    public RuleBasedPlanner(
            PropellerFactory<C> propellerFactory,
            ConfidenceScorer scorer,
            LoomProperties properties,
            PlanTemplateRegistry<C> templateRegistry
    ) {
        this(propellerFactory, scorer, properties, templateRegistry, null);
    }

    protected RuleBasedPlanner(
            PropellerFactory<C> propellerFactory,
            ConfidenceScorer scorer,
            LoomProperties properties,
            PlanTemplateRegistry<C> templateRegistry,
            Planner<C> planOwner
    ) {
        super(propellerFactory, scorer, properties, templateRegistry, planOwner);
    }
}
