package io.github.loom.demo.config;

import io.github.loom.planner.sdk.api.Propeller;
import io.github.loom.planner.sdk.api.PropellerBuilder;
import io.github.loom.planner.sdk.api.PropellerBuilderProvider;
import io.github.loom.planner.sdk.api.Tool;
import io.github.loom.planner.sdk.api.ToolRegistry;
import io.github.loom.planner.sdk.model.Plan;
import io.github.loom.planner.sdk.model.ToolResult;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Configuration
public class DemoConfiguration {

    @Bean
    public Tool<Map<String, Object>> fetchSalesTool() {
        return tool("fetch-sales-tool", Set.of("initial", "data", "sales"), (context, params) -> {
            String period = String.valueOf(context.getOrDefault("period", "2026Q1"));
            List<Map<String, Object>> rows = new ArrayList<>();
            for (int i = 1; i <= 5; i++) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("region", "region-" + i);
                row.put("amount", 1000.0F * i);
                rows.add(row);
            }
            return ToolResult.ok(
                    "fetch-sales-tool",
                    "已获取 " + rows.size() + " 条 " + period + " 销售记录",
                    Map.of("salesRows", rows, "dataFetched", true, "itemCount", rows.size()),
                    3.0F
            );
        });
    }

    @Bean
    public Tool<Map<String, Object>> analyzeSalesTool() {
        return tool("analyze-sales-tool", Set.of("initial", "analysis", "sales"), (context, params) -> {
            Object raw = context.get("salesRows");
            int count = raw instanceof List<?> list ? list.size() : 0;
            boolean anomaly = count > 3;
            return ToolResult.ok(
                    "analyze-sales-tool",
                    "分析完成，共 " + count + " 条记录，异常标记=" + anomaly,
                    Map.of("analysisDone", true, "anomalyDetected", anomaly),
                    4.0F
            );
        });
    }

    @Bean
    public Tool<Map<String, Object>> handleAnomalyTool() {
        return tool("handle-anomaly-tool", Set.of("fallback", "remediation"), (context, params) ->
                ToolResult.ok(
                        "handle-anomaly-tool",
                        "已处理异常数据",
                        Map.of("anomalyResolved", true),
                        2.0F
                ));
    }

    @Bean
    public Tool<Map<String, Object>> cachedSalesTool() {
        return tool("cached-sales-tool", Set.of("cache_first", "fallback", "sales"), (context, params) ->
                ToolResult.ok(
                        "cached-sales-tool",
                        "已从缓存读取销售数据",
                        Map.of("salesRows", List.of(), "dataFetched", true, "fromCache", true),
                        1.0F
                ));
    }

    @Bean
    public PropellerBuilderProvider<Map<String, Object>> salesReportBuilderProvider() {
        return new PropellerBuilderProvider<>() {
            @Override
            public String name() {
                return "sales-report-builder-provider";
            }

            @Override
            public int priority() {
                return 100;
            }

            @Override
            public List<PropellerBuilder<Map<String, Object>>> getBuilders() {
                return List.of(new PropellerBuilder<>() {
                    @Override
                    public String name() {
                        return "sales-report-builder";
                    }

                    @Override
                    public int priority() {
                        return 100;
                    }

                    @Override
                    public boolean matches(Plan<Map<String, Object>> plan) {
                        String text = (plan.name() + " " + plan.request().masterGoal())
                                .toLowerCase(Locale.ROOT);
                        return text.contains("销售") || text.contains("sales") || text.contains("报告");
                    }

                    @Override
                    public Propeller<Map<String, Object>> build(
                            Plan<Map<String, Object>> plan,
                            ToolRegistry<Map<String, Object>> toolRegistry
                    ) {
                        List<Tool<Map<String, Object>>> candidates = toolRegistry.resolve(plan);
                        boolean preferFallback = Boolean.TRUE.equals(plan.context().get("preferFallback"));

                        List<Tool<Map<String, Object>>> selected = new ArrayList<>();
                        for (Tool<Map<String, Object>> candidate : candidates) {
                            boolean wanted = preferFallback
                                    ? candidate.tags().contains("cache_first")
                                    || candidate.tags().contains("fallback")
                                    : candidate.tags().contains("initial")
                                    || candidate.tags().contains("analysis");
                            if (wanted) {
                                selected.add(candidate);
                            }
                        }
                        if (selected.isEmpty()) {
                            return null;
                        }

                        List<Tool<Map<String, Object>>> tools = List.copyOf(selected);
                        return new Propeller<>() {
                            @Override public String name() { return "sales-report-propeller"; }
                            @Override public String goal() { return plan.name(); }
                            @Override public String entity() { return "sales-report"; }
                            @Override public String input() { return "销售数据与期间参数"; }
                            @Override public String output() { return "销售分析报告"; }
                            @Override public Set<String> tags() { return Set.of("sales", "report"); }
                            @Override public List<Tool<Map<String, Object>>> pendingTools() { return tools; }
                            @Override public float progressWeight() { return 1.0F; }
                            @Override public int priority() { return 10; }
                        };
                    }
                });
            }
        };
    }

    private Tool<Map<String, Object>> tool(
            String name,
            Set<String> tags,
            ToolFunction function
    ) {
        return new Tool<>() {
            @Override public String name() { return name; }
            @Override public Set<String> tags() { return tags; }
            @Override public int priority() { return 0; }
            @Override public ToolResult execute(Map<String, Object> context, Map<String, Object> params) {
                return function.apply(context, params);
            }
        };
    }

    @FunctionalInterface
    private interface ToolFunction {
        ToolResult apply(Map<String, Object> context, Map<String, Object> params);
    }
}
