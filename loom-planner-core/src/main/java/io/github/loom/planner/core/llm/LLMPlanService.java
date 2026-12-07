package io.github.loom.planner.core.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.loom.planner.core.config.LoomProperties;
import io.github.loom.planner.sdk.api.Propeller;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.api.ToolRegistry;
import io.github.loom.planner.sdk.decision.PlanDecision;
import io.github.loom.planner.sdk.model.Metrics;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.StepResult;
import io.github.loom.planner.sdk.model.context.ContextLedger;
import io.github.loom.planner.sdk.model.intent.Deliverable;
import io.github.loom.planner.sdk.model.intent.Intent;
import io.github.loom.planner.sdk.model.intent.IntentKind;
import io.github.loom.planner.sdk.model.intent.IntentSet;
import io.github.loom.planner.sdk.model.intent.IntentSource;
import io.github.loom.planner.sdk.model.intent.IntentStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class LLMPlanService {

    private static final Logger log = LoggerFactory.getLogger(LLMPlanService.class);

    private volatile String lastOutcome = "NOT_CALLED";
    private volatile String lastError = "";

    private final LLMClient client;
    private final LLMPromptLoader prompts;
    private final ToolRegistry<Map<String, Object>> toolRegistry;
    private final LoomProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public LLMPlanService(
            LLMClient client,
            LLMPromptLoader prompts,
            ToolRegistry<Map<String, Object>> toolRegistry,
            LoomProperties properties
    ) {
        this.client = client;
        this.prompts = prompts;
        this.toolRegistry = toolRegistry;
        this.properties = properties;
    }

    public boolean available() {
        return client.available();
    }

    public String lastOutcome() {
        return lastOutcome;
    }

    public String lastError() {
        return lastError;
    }

    public List<Plan<Map<String, Object>>> expand(Plan<Map<String, Object>> plan, int count) {
        if (!client.available()) {
            lastOutcome = "DISABLED_OR_NO_API_KEY";
            lastError = "";
            log.debug("LLM planning skipped: llm disabled or api key missing");
            return List.of();
        }
        try {
            String response = client.chat(
                    prompts.system("plan.system"),
                    userPrompt(plan, count),
                    plan.context()
            );
            JsonNode root = objectMapper.readTree(LLMJson.strip(response));
            JsonNode relationNode = root.path("taskRelation");
            if (relationNode.isObject()) {
                Plan.SubPlansMode taskRelation = parseTaskRelation(relationNode);
                plan.setSubPlansMode(taskRelation);
                recordTaskRelation(plan, taskRelation);
            }
            JsonNode tasks = root.path("tasks");
            if (!tasks.isArray() || tasks.isEmpty()) {
                lastOutcome = "EMPTY_OR_INVALID_RESPONSE";
                lastError = "";
                log.warn("LLM plan response has no tasks: {}", abbreviate(response));
                return List.of();
            }

            List<Plan<Map<String, Object>>> children = new ArrayList<>();
            int limit = Math.min(tasks.size(), Math.max(1, count));
            for (int i = 0; i < limit; i++) {
                JsonNode task = tasks.get(i);
                String name = text(task, "name", "LLM 子任务-" + (i + 1));
                String goal = text(task, "goal", name);
                String toolName = text(task, "toolName", "");
                List<String> dependsOn = textList(task, "dependsOn");
                if (dependsOn.isEmpty()) {
                    dependsOn = List.of("用户输入");
                }
                List<Intent> constraintIntents = parseTaskIntents(
                        task,
                        "constraintIntentGraph",
                        IntentKind.CONSTRAINT,
                        "constraint",
                        i
                );
                List<Intent> goalIntents = parseTaskIntents(
                        task,
                        "goalIntents",
                        IntentKind.GOAL,
                        "goal",
                        i
                );
                Plan<Map<String, Object>> child = childPlan(
                        plan,
                        name,
                        goal,
                        toolName,
                        dependsOn,
                        constraintIntents,
                        goalIntents,
                        i
                );
                if (child != null) {
                    children.add(child);
                }
            }
            if (!children.isEmpty()) {
                mark(plan);
                lastOutcome = "EXPANDED";
                lastError = "";
                log.info("LLM plan expanded: children={}", children.size());
            } else {
                lastOutcome = "NO_USABLE_TASK";
                lastError = "";
                log.warn("LLM plan response tasks are not usable: {}", abbreviate(response));
            }
            return children;
        } catch (Exception exception) {
            lastOutcome = "ERROR";
            lastError = exception.getMessage() == null ? exception.toString() : exception.getMessage();
            log.warn("LLM plan expansion failed, fallback to built-in planner: {}", lastError);
            return List.of();
        }
    }

    public PlanDecision<Map<String, Object>> decide(
            Plan<Map<String, Object>> plan,
            StepResult lastResult,
            Metrics metrics
    ) {
        if (!client.available()) {
            return null;
        }
        try {
            String response = client.chat(
                    prompts.system("plan.decision.system"),
                    decisionPrompt(plan, lastResult, metrics),
                    plan.context()
            );
            JsonNode root = objectMapper.readTree(LLMJson.strip(response));
            String action = text(root, "action", "NONE").toUpperCase();
            String reason = text(root, "reason", "LLM 决策");

            return switch (action) {
                case "RESET_PLAN" -> PlanDecision.resetPlan(reason);
                case "STOP_PLAN" -> PlanDecision.stopPlan(reason);
                case "SWITCH_PLAN" -> PlanDecision.switchPlan(text(root, "targetPlanId", ""), reason);
                case "ROLLBACK" -> PlanDecision.rollback(text(root, "anchorId", ""), reason);
                default -> null;
            };
        } catch (Exception ignored) {
            return null;
        }
    }

    public IntentSet extractIntents(PlanRequest request, Map<String, Object> context) {
        if (!client.available()) {
            return IntentSet.empty();
        }
        try {
            String response = client.chat(
                    prompts.system("plan.intent.system"),
                    intentPrompt(request),
                    context
            );
            JsonNode root = objectMapper.readTree(LLMJson.strip(response));
            JsonNode intentsNode = root.path("intents");
            if (!intentsNode.isArray() || intentsNode.isEmpty()) {
                lastOutcome = "NO_INTENTS";
                return IntentSet.empty();
            }

            List<Intent> intents = new ArrayList<>();
            for (int i = 0; i < intentsNode.size(); i++) {
                JsonNode node = intentsNode.get(i);
                String name = text(node, "name", "");
                if (name.isBlank()) {
                    continue;
                }
                String deliverableType = text(node, "deliverableType", "");
                String proof = text(node, "proof", "");
                Deliverable deliverable = deliverableType.isBlank()
                        ? null
                        : new Deliverable(deliverableType, proof, textList(node, "acceptanceCriteria"));
                IntentStatus status = deliverable == null || !deliverable.deliverable()
                        ? IntentStatus.WISH
                        : IntentStatus.CANDIDATE;
                intents.add(new Intent(
                        "intent.llm." + (i + 1),
                        name,
                        text(node, "description", name),
                        parseIntentKind(text(node, "kind", "ACTION")),
                        IntentSource.LLM,
                        status,
                        Math.max(0.05F, Math.min(0.95F, (float) node.path("confidence").asDouble(0.7D))),
                        deliverable,
                        textList(node, "requiredContextKeys"),
                        Set.of("llm"),
                        null
                ));
            }
            if (!intents.isEmpty()) {
                lastOutcome = "INTENTS_EXTRACTED";
                return new IntentSet(intents.get(0).id(), intents);
            }
            lastOutcome = "NO_INTENTS";
            return IntentSet.empty();
        } catch (Exception exception) {
            lastOutcome = "INTENT_ERROR";
            lastError = exception.getMessage() == null ? exception.toString() : exception.getMessage();
            return IntentSet.empty();
        }
    }

    private Plan<Map<String, Object>> childPlan(
            Plan<Map<String, Object>> parent,
            String name,
            String goal,
            String toolName,
            List<String> dependsOn,
            List<Intent> constraintIntents,
            List<Intent> goalIntents,
            int ordinal
    ) {
        Map<String, Object> inputs = new LinkedHashMap<>(parent.request().inputs());
        inputs.put("llmGenerated", true);
        inputs.put("llmOrdinal", ordinal);
        inputs.put("llmDependsOn", dependsOn);
        PlanRequest request = PlanRequest.of(
                goal,
                inputs,
                parent.depth() + 1,
                parent.request().topK()
        );

        List<Tool<Map<String, Object>>> tools = toolName.isBlank()
                ? List.of()
                : toolRegistry.findByName(toolName);

        Plan<Map<String, Object>> plan;
        if (tools.isEmpty()) {
            plan = Plan.undetermined(
                    name,
                    request,
                    parent.planner(),
                    parent.context(),
                    parent,
                    parent.initPolicy()
            );
            plan.setConfidence(0.65F - ordinal * 0.02F);
            plan.setEstimatedCost(2.0F);
        } else {
            Tool<Map<String, Object>> tool = tools.get(0);
            Propeller<Map<String, Object>> propeller = new Propeller<>() {
                @Override public String name() { return tool.name(); }
                @Override public String goal() { return goal; }
                @Override public String entity() { return tool.entity(); }
                @Override public String input() { return tool.input(); }
                @Override public String output() { return tool.output(); }
                @Override public Set<String> tags() { return tool.tags(); }
                @Override public List<Tool<Map<String, Object>>> pendingTools() { return List.of(tool); }
                @Override public float progressWeight() { return 1.0F; }
                @Override public int priority() { return tool.priority(); }
            };
            plan = Plan.determined(
                    name,
                    request,
                    parent.planner(),
                    parent.context(),
                    propeller,
                    parent,
                    parent.initPolicy()
            );
            plan.setConfidence(0.85F - ordinal * 0.02F);
            plan.setEstimatedCost(2.0F);
        }

        for (Intent intent : constraintIntents) {
            plan.addSupportIntent(intent);
        }
        for (Intent intent : goalIntents) {
            plan.addGoalIntent(intent);
        }
        return plan;
    }

    private Plan.SubPlansMode parseTaskRelation(JsonNode node) {
        Plan.SubPlansMode.Dependency dependency = parseEnum(
                node,
                "dependency",
                Plan.SubPlansMode.Dependency.class,
                Plan.SubPlansMode.Dependency.INDEPENDENT
        );
        Plan.SubPlansMode.Schedule schedule = parseEnum(
                node,
                "schedule",
                Plan.SubPlansMode.Schedule.class,
                Plan.SubPlansMode.Schedule.SEQUENTIAL
        );
        Plan.SubPlansMode.FailurePolicy failurePolicy = parseEnum(
                node,
                "failurePolicy",
                Plan.SubPlansMode.FailurePolicy.class,
                Plan.SubPlansMode.FailurePolicy.CANCEL_REST
        );
        return new Plan.SubPlansMode(dependency, schedule, failurePolicy);
    }

    private <E extends Enum<E>> E parseEnum(
            JsonNode node,
            String field,
            Class<E> enumType,
            E fallback
    ) {
        String raw = text(node, field, "").trim().toUpperCase();
        for (E candidate : enumType.getEnumConstants()) {
            if (candidate.name().equals(raw)) {
                return candidate;
            }
        }
        return fallback;
    }

    @SuppressWarnings("unchecked")
    private void recordTaskRelation(Plan<Map<String, Object>> plan, Plan.SubPlansMode relation) {
        Object rawContext = plan.context();
        if (!(rawContext instanceof Map<?, ?> raw)) {
            return;
        }
        Map<String, Object> context = (Map<String, Object>) raw;
        context.put("llm.taskRelation." + plan.id(), relation);
        ContextLedger.getOrCreate(context).recordPlanning(
                "llm.taskRelation." + plan.id(),
                relation.dependency() + "/" + relation.schedule() + "/" + relation.failurePolicy(),
                "LLMPlanService"
        );
    }

    private List<Intent> parseTaskIntents(
            JsonNode task,
            String field,
            IntentKind kind,
            String idPrefix,
            int taskOrdinal
    ) {
        List<Intent> intents = new ArrayList<>();
        JsonNode nodes = task.path(field);
        if (!nodes.isArray() || nodes.isEmpty()) {
            return intents;
        }
        for (int i = 0; i < nodes.size(); i++) {
            JsonNode node = nodes.get(i);
            String name = text(node, "name", "");
            if (name.isBlank()) {
                continue;
            }
            String action = text(node, "action", "");
            String goal = text(node, "goal", action);
            String description = goal.isBlank() ? name : name + "：" + goal;
            String deliverableType = intentType(kind, name);
            String proof = text(node, "proof", "");
            List<String> requiredContext = new ArrayList<>(textList(node, "requiredContextKeys"));
            List<String> dependsOn = textList(node, "dependsOn");
            if (dependsOn.isEmpty()) {
                dependsOn = List.of("上下文");
            }
            for (String dependency : dependsOn) {
                if (!requiredContext.contains(dependency)) {
                    requiredContext.add(dependency);
                }
            }
            intents.add(new Intent(
                    "llm." + idPrefix + "." + taskOrdinal + "." + i,
                    name,
                    description,
                    kind,
                    IntentSource.LLM,
                    IntentStatus.CANDIDATE,
                    0.75F,
                    new Deliverable(deliverableType, proof, textList(node, "acceptanceCriteria")),
                    requiredContext,
                    Set.of("llm", kind.name()),
                    null
            ));
        }
        return intents;
    }

    private String intentType(IntentKind kind, String name) {
        String suffix = name.replaceAll("[^A-Za-z0-9\\u4e00-\\u9fff]+", "_");
        if (suffix.isBlank()) {
            suffix = "intent";
        }
        return (kind == IntentKind.CONSTRAINT ? "constraint." : "report.section.") + suffix;
    }

    private String userPrompt(Plan<Map<String, Object>> plan, int count) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("masterGoal: ").append(plan.request().masterGoal()).append('\n');
        prompt.append("planName: ").append(plan.name()).append('\n');
        prompt.append("depth: ").append(plan.depth()).append('\n');
        prompt.append("topK: ").append(Math.max(1, count)).append('\n');
        prompt.append("availableTools:\n");
        for (Tool<Map<String, Object>> tool : toolRegistry.all()) {
            prompt.append("- ")
                    .append(tool.name())
                    .append(" entity=").append(tool.entity())
                    .append(" input=").append(tool.input())
                    .append(" output=").append(tool.output())
                    .append(" tags=").append(tool.tags())
                    .append('\n');
        }
        prompt.append("contextKeys: ").append(plan.context() == null
                ? "[]" : plan.context().keySet()).append('\n');
        return prompt.toString();
    }

    private String decisionPrompt(
            Plan<Map<String, Object>> plan,
            StepResult lastResult,
            Metrics metrics
    ) {
        return "planId=" + plan.id()
                + "\nlastSuccess=" + lastResult.success()
                + "\nlastError=" + lastResult.error()
                + "\nfailureCount=" + metrics.failureCount()
                + "\ncompletion=" + metrics.completion()
                + "\n请输出 JSON：{\"action\":\"NONE|RESET_PLAN|STOP_PLAN|SWITCH_PLAN|ROLLBACK\",\"reason\":\"...\",\"targetPlanId\":\"...\",\"anchorId\":\"...\"}";
    }

    private String intentPrompt(PlanRequest request) {
        return "masterGoal: " + request.masterGoal()
                + "\ninputs: " + request.inputs()
                + "\n请识别为交付报告所需补充的意图。每个意图必须给出可验证交付物；无法交付的意图必须标注为 WISH。"
                + "\n请输出 JSON：{\"intents\":[{\"name\":\"...\",\"description\":\"...\",\"kind\":\"REPORT|CONSTRAINT|GOAL|CONTEXT_ACQUISITION|ACTION|VERIFICATION\",\"deliverableType\":\"...\",\"proof\":\"...\",\"acceptanceCriteria\":[\"...\"],\"requiredContextKeys\":[\"...\"],\"confidence\":0.8}]}";
    }

    private List<String> textList(JsonNode node, String field) {
        List<String> values = new ArrayList<>();
        JsonNode array = node.path(field);
        if (!array.isArray()) {
            return values;
        }
        for (JsonNode item : array) {
            String value = item.asText();
            if (!value.isBlank()) {
                values.add(value);
            }
        }
        return values;
    }

    private IntentKind parseIntentKind(String raw) {
        String value = raw == null ? "" : raw.trim().toUpperCase();
        return switch (value) {
            case "REPORT" -> IntentKind.REPORT;
            case "CONSTRAINT" -> IntentKind.CONSTRAINT;
            case "GOAL" -> IntentKind.GOAL;
            case "CONTEXT_ACQUISITION", "CONTEXT" -> IntentKind.CONTEXT_ACQUISITION;
            case "VERIFICATION" -> IntentKind.VERIFICATION;
            default -> IntentKind.ACTION;
        };
    }

    private String abbreviate(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= 300 ? text : text.substring(0, 300) + "...";
    }

    private String text(JsonNode node, String field, String fallback) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() || value.asText().isBlank()
                ? fallback : value.asText();
    }

    private void mark(Plan<Map<String, Object>> plan) {
        ContextLedger.getOrCreate(plan.context()).setFlag(plan.id(), "llmExpanded", true);
    }
}
