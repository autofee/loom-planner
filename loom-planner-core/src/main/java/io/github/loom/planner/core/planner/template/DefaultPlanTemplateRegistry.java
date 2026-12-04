package io.github.loom.planner.core.planner.template;

import io.github.loom.planner.sdk.api.PlanTemplate;
import io.github.loom.planner.sdk.api.PlanTemplateRegistry;
import io.github.loom.planner.sdk.model.Plan;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class DefaultPlanTemplateRegistry<C> implements PlanTemplateRegistry<C> {

    private final List<PlanTemplate<C>> templates = new ArrayList<>();

    @Override
    public void register(PlanTemplate<C> template) {
        if (template == null) {
            return;
        }
        templates.removeIf(existing -> existing.name().equals(template.name()));
        templates.add(template);
        templates.sort(Comparator.comparingInt(PlanTemplate<C>::priority).reversed());
    }

    @Override
    public PlanTemplate<C> findMatching(Plan<C> plan) {
        for (PlanTemplate<C> template : templates) {
            if (template.matches(plan)) {
                return template;
            }
        }
        return null;
    }

    @Override
    public List<PlanTemplate<C>> all() {
        return List.copyOf(templates);
    }
}
