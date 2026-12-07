package io.github.loom.demo.web;

import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.core.engine.LoomTemplate;
import io.github.loom.planner.core.llm.LLMClient;
import io.github.loom.planner.core.llm.LLMPlanService;
import io.github.loom.planner.core.llm.LLMPromptLoader;
import io.github.loom.planner.core.planner.QuickRulePlanner;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanExecutionRecord;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.RunResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/loom")
public class LoomController {

    private final LoomTemplate loom;
    private final PlannerSelection plannerSelection;
    private final LoomProperties properties;
    private final LLMPlanService llmPlanService;
    private final LLMClient llmClient;
    private final LLMPromptLoader promptLoader;

    public LoomController(
            LoomTemplate loom,
            PlannerSelection plannerSelection,
            LoomProperties properties,
            LLMPlanService llmPlanService,
            LLMClient llmClient,
            LLMPromptLoader promptLoader
    ) {
        this.loom = loom;
        this.plannerSelection = plannerSelection;
        this.properties = properties;
        this.llmPlanService = llmPlanService;
        this.llmClient = llmClient;
        this.promptLoader = promptLoader;
    }

    @PostMapping("/run")
    public RunResponse run(@RequestBody(required = false) RunRequest request) {
        RunRequest actual = request == null
                ? new RunRequest(null, null, null, false, PlannerSelection.DEFAULT)
                : request;

        String goal = isBlank(actual.goal()) ? "生成销售分析报告" : actual.goal();
        String period = isBlank(actual.period()) ? "2026Q1" : actual.period();
        String planner = isBlank(actual.planner()) ? PlannerSelection.DEFAULT : actual.planner();

        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("period", period);
        inputs.put("preferFallback", actual.useFallback());

        int topK = actual.topK() == null || actual.topK() < 1 ? 3 : actual.topK();
        plannerSelection.select(planner);
        try {
            RunResult result = loom.execute(PlanRequest.of(goal, inputs, 0, topK));
            return toResponse(result, planner);
        } finally {
            plannerSelection.clear();
        }
    }

    @PostMapping("/anchor/{runId}")
    public Map<String, Object> markAnchor(
            @PathVariable String runId,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        String anchorId = body == null ? "default" : String.valueOf(body.getOrDefault("anchorId", "default"));
        loom.markAnchor(runId, anchorId);
        return Map.of("runId", runId, "anchorId", anchorId);
    }

    @PostMapping("/rollback/{runId}")
    public RunResponse rollback(
            @PathVariable String runId,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        String anchorId = body == null ? "default" : String.valueOf(body.getOrDefault("anchorId", "default"));
        return toResponse(loom.rollbackToAnchor(runId, anchorId), PlannerSelection.DEFAULT);
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("status", "UP", "module", "loom-demo");
    }

    @GetMapping("/presets")
    public List<Map<String, Object>> presets() {
        return List.of(
                Map.of("name", "标准分析", "goal", "生成销售分析报告", "useFallback", false),
                Map.of("name", "降级读取", "goal", "使用缓存数据生成销售简报", "useFallback", true)
        );
    }

    @GetMapping("/planners")
    public List<Map<String, Object>> planners() {
        return List.of(
                Map.of("id", "mainPlanner", "name", "主 Planner", "description", "快速规则 → LLM 保守兜底 → 规则兜底"),
                Map.of("id", "quickRulePlanner", "name", "快速规则 Planner", "description", "根计划固定展开为六步，无 LLM 调用"),
                Map.of("id", "ruleBasedPlanner", "name", "规则 Planner", "description", "模板 + 规则，无 LLM 调用"),
                Map.of("id", "llmBasePlanner", "name", "LLM Planner", "description", "LLM 优先，失败自动回退规则 Planner"),
                Map.of("id", "holdbackRulePlanner", "name", "兜底规则 Planner", "description", "模板 + 规则，作为 LLM 失败后的兜底")
        );
    }

    @GetMapping("/llm/status")
    public Map<String, Object> llmStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("llmEnabled", properties.isLlmEnabled());
        status.put("apiKeyPresent", apiKeyPresent());
        status.put("available", llmPlanService.available());
        status.put("baseUrl", properties.getLlmBaseUrl());
        status.put("endpoint", llmClient.endpoint());
        status.put("model", properties.getLlmModel());
        status.put("config", properties.getLlmConfig());
        status.put("lastOutcome", llmPlanService.lastOutcome());
        status.put("lastError", llmPlanService.lastError());
        return status;
    }

    @GetMapping("/prompt/keys")
    public List<Map<String, Object>> promptKeys() {
        List<Map<String, Object>> keys = new ArrayList<>();
        for (String key : promptLoader.keys()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("key", key);
            item.put("preview", promptLoader.system(key));
            keys.add(item);
        }
        return keys;
    }

    @PostMapping("/prompt/chat")
    public Map<String, Object> promptChat(@RequestBody(required = false) PromptTestRequest request) {
        PromptTestRequest actual = request == null
                ? new PromptTestRequest("plan.system", "分析一下销售数据，给我一个方案。", Map.of())
                : request;
        String key = isBlank(actual.key()) ? "plan.system" : actual.key();
        String userPrompt = isBlank(actual.userPrompt()) ? "分析一下销售数据，给我一个方案。" : actual.userPrompt();
        Map<String, Object> context = actual.context() == null ? Map.of() : actual.context();
        boolean systemPromptOverridden = !isBlank(actual.systemPrompt());
        String systemPrompt = systemPromptOverridden ? actual.systemPrompt() : promptLoader.system(key);
        String response = "";
        String error = "";
        try {
            response = llmClient.chatWithoutTools(systemPrompt, userPrompt, context);
        } catch (Exception exception) {
            error = exception.getMessage() == null ? exception.toString() : exception.getMessage();
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("key", key);
        result.put("available", llmPlanService.available());
        result.put("systemPromptOverridden", systemPromptOverridden);
        result.put("systemPrompt", systemPrompt);
        result.put("userPrompt", userPrompt);
        result.put("response", response);
        result.put("error", error);
        return result;
    }

    @GetMapping("/quick-rule-steps")
    public List<Map<String, Object>> quickRuleSteps() {
        List<Map<String, Object>> steps = new ArrayList<>();
        for (String step : QuickRulePlanner.ROOT_PLAN_NAMES) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", step);
            item.put("skippable", QuickRulePlanner.COGNITION_SETUP_NAME.equals(step));
            steps.add(item);
        }
        return steps;
    }

    @PostMapping("/quick-rule-step")
    public RunResponse quickRuleStep(@RequestBody(required = false) QuickRuleStepRequest request) {
        QuickRuleStepRequest actual = request == null
                ? new QuickRuleStepRequest(null, null, null, null, false)
                : request;
        String goal = isBlank(actual.goal()) ? "分析一下销售数据，给我一个方案。" : actual.goal();
        String step = isBlank(actual.step())
                ? QuickRulePlanner.ROOT_PLAN_NAMES.get(0)
                : actual.step();
        if (!QuickRulePlanner.ROOT_PLAN_NAMES.contains(step)) {
            step = QuickRulePlanner.ROOT_PLAN_NAMES.get(0);
        }
        String period = isBlank(actual.period()) ? "2026Q1" : actual.period();
        int topK = actual.topK() == null || actual.topK() < 1 ? 3 : actual.topK();

        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("period", period);
        inputs.put("preferFallback", false);
        inputs.put(QuickRulePlanner.SKIP_COGNITION_KEY, actual.skipCognitionSetup());
        inputs.put(QuickRulePlanner.SELECTED_STEP_KEY, step);

        plannerSelection.select("quickRulePlanner");
        try {
            RunResult result = loom.execute(PlanRequest.of(goal, inputs, 0, topK));
            return toResponse(result, "quickRulePlanner");
        } finally {
            plannerSelection.clear();
        }
    }

    private boolean apiKeyPresent() {
        if (!isBlank(properties.getLlmApiKey())) {
            return true;
        }
        return !isBlank(System.getenv("LLM_API_KEY")) || !isBlank(System.getenv("OPENAI_API_KEY"));
    }

    private RunResponse toResponse(RunResult result, String planner) {
        return new RunResponse(
                result.runId(),
                planner,
                result.metrics().completion(),
                result.metrics().deviation(),
                result.metrics().totalCost(),
                result.terminalReason(),
                result.finalOutput(),
                result.trace().size(),
                planTree(result.rootPlan(), 0),
                result.trace(),
                result.reportValidation(),
                result.contextEntries(),
                result.intents()
        );
    }

    private Map<String, Object> planTree(Plan<?> plan, int depth) {
        Map<String, Object> tree = new LinkedHashMap<>();
        if (plan == null || depth > 4) {
            return tree;
        }

        tree.put("id", plan.id());
        tree.put("name", plan.name());
        tree.put("kind", String.valueOf(plan.kind()));
        tree.put("status", String.valueOf(plan.status()));
        tree.put("composition", String.valueOf(plan.composition()));
        tree.put("subPlansMode", plan.subPlansMode());
        tree.put("metaIntent", plan.metaIntent());
        tree.put("supportIntents", plan.supportIntents());
        tree.put("goalIntents", plan.goalIntents());
        tree.put("confidence", plan.confidence());
        tree.put("estimatedCost", plan.estimatedCost());
        tree.put("currentIndex", plan.currentIndex());
        tree.put("currentSubPlanIndex", plan.currentSubPlanIndex());

        if (plan.propeller() != null) {
            Map<String, Object> propeller = new LinkedHashMap<>();
            propeller.put("name", plan.propeller().name());
            propeller.put("goal", plan.propeller().goal());
            propeller.put("entity", plan.propeller().entity());
            propeller.put("input", plan.propeller().input());
            propeller.put("output", plan.propeller().output());
            propeller.put("tools", plan.propeller().pendingTools().stream()
                    .map(tool -> tool.name())
                    .toList());
            tree.put("propeller", propeller);
        }

        List<Map<String, Object>> pending = new ArrayList<>();
        for (Plan<?> child : plan.pendingPlans()) {
            pending.add(planTree(child, depth + 1));
        }
        tree.put("pendingPlans", pending);

        List<Map<String, Object>> subPlans = new ArrayList<>();
        for (Plan<?> child : plan.subPlans()) {
            subPlans.add(planTree(child, depth + 1));
        }
        tree.put("subPlans", subPlans);

        List<Map<String, Object>> history = new ArrayList<>();
        List<?> records = plan.history().all();
        int from = Math.max(0, records.size() - 10);
        for (int i = from; i < records.size(); i++) {
            PlanExecutionRecord<?> record = (PlanExecutionRecord<?>) records.get(i);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("action", record.action());
            item.put("detail", record.detail());
            history.add(item);
        }
        tree.put("history", history);
        return tree;
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
