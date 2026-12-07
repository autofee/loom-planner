package io.github.loom.planner.core.planner;

import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.core.planner.template.DefaultPlanTemplateRegistry;
import io.github.loom.planner.core.support.DefaultToolRegistry;
import io.github.loom.planner.core.support.PropellerBuilderRegistry;
import io.github.loom.planner.core.support.PropellerFactory;
import io.github.loom.planner.core.support.RuleBasedConfidenceScorer;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.context.ContextLedger;
import io.github.loom.planner.sdk.model.context.ContextLayer;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuickRulePlannerTest {

    @Test
    void shouldExpandRootIntoSixFixedPlans() {
        LoomProperties properties = new LoomProperties();
        QuickRulePlanner<Map<String, Object>> planner = new QuickRulePlanner<>(
                new PropellerFactory<>(new PropellerBuilderRegistry<>(), new DefaultToolRegistry<>()),
                new RuleBasedConfidenceScorer(),
                properties,
                new DefaultPlanTemplateRegistry<>()
        );
        Map<String, Object> context = new LinkedHashMap<>();

        Plan<Map<String, Object>> root = planner.plan(
                PlanRequest.of("测试目标", Map.of(), 0, 3),
                context
        );
        List<Plan<Map<String, Object>>> children = planner.expand(root, 3);

        assertNull(root.parentPlan());
        assertEquals(QuickRulePlanner.ROOT_PLAN_NAMES, children.stream().map(Plan::name).toList());
        assertTrue(children.stream().allMatch(Plan::isUndetermined));
        assertTrue(children.stream().allMatch(child -> child.parentPlan() == root));
        assertEquals("QUICK_RULE_EXPANDED", root.history().last().action());
        assertTrue(ContextLedger.from(context).isFlag(root.id(), "templateExpanded"));
        assertEquals(1, ContextLedger.from(context).byLayer(ContextLayer.COGNITION).size());
    }

    @Test
    void shouldSkipCognitionSetupWhenRequested() {
        LoomProperties properties = new LoomProperties();
        QuickRulePlanner<Map<String, Object>> planner = new QuickRulePlanner<>(
                new PropellerFactory<>(new PropellerBuilderRegistry<>(), new DefaultToolRegistry<>()),
                new RuleBasedConfidenceScorer(),
                properties,
                new DefaultPlanTemplateRegistry<>()
        );
        Map<String, Object> context = new LinkedHashMap<>();
        context.put(QuickRulePlanner.SKIP_COGNITION_KEY, Boolean.TRUE);

        Plan<Map<String, Object>> root = planner.plan(
                PlanRequest.of("测试目标", Map.of(), 0, 3),
                context
        );
        List<Plan<Map<String, Object>>> children = planner.expand(root, 3);

        assertEquals(5, children.size());
        assertTrue(children.stream().noneMatch(
                child -> QuickRulePlanner.COGNITION_SETUP_NAME.equals(child.name())
        ));
    }

    @Test
    void shouldExpandOnlySelectedStep() {
        LoomProperties properties = new LoomProperties();
        QuickRulePlanner<Map<String, Object>> planner = new QuickRulePlanner<>(
                new PropellerFactory<>(new PropellerBuilderRegistry<>(), new DefaultToolRegistry<>()),
                new RuleBasedConfidenceScorer(),
                properties,
                new DefaultPlanTemplateRegistry<>()
        );
        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put(QuickRulePlanner.SELECTED_STEP_KEY, "分析拆解意图");
        Plan<Map<String, Object>> root = planner.plan(
                PlanRequest.of("测试目标", inputs, 0, 3),
                new LinkedHashMap<>()
        );

        List<Plan<Map<String, Object>>> children = planner.expand(root, 3);

        assertEquals(1, children.size());
        assertEquals("分析拆解意图", children.get(0).name());
    }

    @Test
    void shouldLeaveNonRootPlanToLaterStages() {
        LoomProperties properties = new LoomProperties();
        QuickRulePlanner<Map<String, Object>> planner = new QuickRulePlanner<>(
                new PropellerFactory<>(new PropellerBuilderRegistry<>(), new DefaultToolRegistry<>()),
                new RuleBasedConfidenceScorer(),
                properties,
                new DefaultPlanTemplateRegistry<>()
        );
        Map<String, Object> context = new LinkedHashMap<>();
        Plan<Map<String, Object>> root = planner.plan(
                PlanRequest.of("测试目标", Map.of(), 0, 3),
                context
        );
        Plan<Map<String, Object>> child = Plan.undetermined(
                "子计划",
                PlanRequest.of("子计划", Map.of(), 1, 3),
                planner,
                context,
                root,
                root.initPolicy()
        );

        assertTrue(planner.expand(child, 3).isEmpty());
    }
}
