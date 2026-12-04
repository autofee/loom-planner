package io.github.loom.demo.web;

import io.github.loom.planner.core.engine.LoomTemplate;
import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.RunResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/loom")
public class LoomController {

    private final LoomTemplate loom;

    public LoomController(LoomTemplate loom) {
        this.loom = loom;
    }

    @PostMapping("/run")
    public RunResponse run(@RequestBody(required = false) RunRequest request) {
        RunRequest actual = request == null
                ? new RunRequest(null, null, null, false)
                : request;

        String goal = isBlank(actual.goal()) ? "生成销售分析报告" : actual.goal();
        String period = isBlank(actual.period()) ? "2026Q1" : actual.period();

        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("period", period);
        inputs.put("preferFallback", actual.useFallback());

        int topK = actual.topK() == null || actual.topK() < 1 ? 3 : actual.topK();
        RunResult result = loom.execute(PlanRequest.of(goal, inputs, 0, topK));
        return toResponse(result);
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
        return toResponse(loom.rollbackToAnchor(runId, anchorId));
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

    private RunResponse toResponse(RunResult result) {
        return new RunResponse(
                result.runId(),
                result.metrics().completion(),
                result.metrics().deviation(),
                result.metrics().totalCost(),
                result.terminalReason(),
                result.finalOutput(),
                result.trace().size()
        );
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
