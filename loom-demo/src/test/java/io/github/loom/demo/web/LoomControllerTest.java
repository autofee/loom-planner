package io.github.loom.demo.web;

import io.github.loom.demo.app.LoomDemoApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.ResponseEntity;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        classes = LoomDemoApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
class LoomControllerTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void shouldRenderThymeleafPages() {
        for (String path : List.of("/", "/prompt-test", "/quick-rule-step-test", "/components",
                "/components/tools", "/components/builders", "/components/providers",
                "/components/templates", "/components/graphs")) {
            ResponseEntity<String> response = restTemplate.getForEntity(path, String.class);
            assertEquals(200, response.getStatusCode().value(), path);
            assertTrue(response.getBody() != null && response.getBody().contains("<main"), path);
        }
    }

    @Test
    void shouldListComponentsThroughHttp() {
        ResponseEntity<Map> response = restTemplate.getForEntity("/api/loom/components", Map.class);

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody() != null);
        assertTrue(((List<?>) response.getBody().get("tools")).size() > 0);
        assertTrue(((List<?>) response.getBody().get("propellerBuilders")).size() > 0);
        assertTrue(((List<?>) response.getBody().get("planTemplates")).size() > 0);
        assertTrue(((List<?>) response.getBody().get("graphDefinitions")).size() > 0);
    }

    @Test
    void shouldRunPlanThroughHttp() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("goal", "生成销售分析报告");
        body.put("period", "2026Q1");
        body.put("topK", 3);
        body.put("useFallback", false);
        body.put("planner", "ruleBasedPlanner");

        ResponseEntity<Map> response = restTemplate.postForEntity("/api/loom/run", body, Map.class);

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody() != null);
        assertEquals("ruleBasedPlanner", response.getBody().get("planner"));
        assertTrue(Double.parseDouble(String.valueOf(response.getBody().get("completion"))) > 0.0D);
        assertTrue(response.getBody().containsKey("reportValidation"));
        assertTrue(response.getBody().containsKey("contextEntries"));
        assertTrue(response.getBody().containsKey("intents"));
    }

    @Test
    void shouldRunPlanWithLlmPlannerSelection() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("goal", "生成销售分析报告");
        body.put("planner", "llmBasePlanner");

        ResponseEntity<Map> response = restTemplate.postForEntity("/api/loom/run", body, Map.class);

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody() != null);
        assertEquals("llmBasePlanner", response.getBody().get("planner"));
    }

    @Test
    void shouldExposeLlmStatus() {
        ResponseEntity<Map> response = restTemplate.getForEntity("/api/loom/llm/status", Map.class);

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody() != null);
        assertTrue(response.getBody().containsKey("llmEnabled"));
        assertTrue(response.getBody().containsKey("available"));
        assertTrue(response.getBody().containsKey("lastOutcome"));
    }

    @Test
    void shouldListPromptKeys() {
        ResponseEntity<List> response = restTemplate.getForEntity("/api/loom/prompt/keys", List.class);

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody() != null);
        assertTrue(response.getBody().stream().anyMatch(item ->
                "plan.system".equals(((Map<?, ?>) item).get("key"))));
    }

    @Test
    void shouldListQuickRuleSteps() {
        ResponseEntity<List> response = restTemplate.getForEntity("/api/loom/quick-rule-steps", List.class);

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody() != null);
        assertTrue(response.getBody().stream().anyMatch(item ->
                "分析拆解意图".equals(((Map<?, ?>) item).get("name"))));
    }

    @Test
    void shouldRunSelectedQuickRuleStep() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("goal", "分析一下销售数据，给我一个方案。");
        body.put("step", "制定整体计划");
        body.put("skipCognitionSetup", true);

        ResponseEntity<Map> response = restTemplate.postForEntity("/api/loom/quick-rule-step", body, Map.class);

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody() != null);
        Map<?, ?> planTree = (Map<?, ?>) response.getBody().get("planTree");
        List<?> pending = (List<?>) planTree.get("pendingPlans");
        assertEquals(1, pending.size());
        assertEquals("制定整体计划", ((Map<?, ?>) pending.get(0)).get("name"));
    }

    @Test
    void shouldListPlanners() {
        ResponseEntity<List> response = restTemplate.getForEntity("/api/loom/planners", List.class);

        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody() != null);
        assertTrue(response.getBody().size() >= 2);
    }
}
