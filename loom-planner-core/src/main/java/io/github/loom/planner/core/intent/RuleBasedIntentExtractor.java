package io.github.loom.planner.core.intent;

import io.github.loom.planner.sdk.model.PlanRequest;
import io.github.loom.planner.sdk.model.intent.Deliverable;
import io.github.loom.planner.sdk.model.intent.Intent;
import io.github.loom.planner.sdk.model.intent.IntentKind;
import io.github.loom.planner.sdk.model.intent.IntentSet;
import io.github.loom.planner.sdk.model.intent.IntentSource;
import io.github.loom.planner.sdk.model.intent.IntentStatus;
import io.github.loom.planner.sdk.model.report.ReportContract;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public class RuleBasedIntentExtractor implements IntentExtractor {

    private static final String PRIMARY_ID = "intent.report";

    @Override
    public IntentSet extract(PlanRequest request, Map<String, Object> context) {
        String text = requestText(request);
        ReportContract contract = contract(context);
        List<Intent> intents = new ArrayList<>();

        Intent primary = Intent.reportIntent(
                PRIMARY_ID,
                "生成报告",
                Deliverable.report(acceptanceCriteria(contract))
        );
        intents.add(primary);

        addIfMatches(
                intents,
                "intent.email",
                "发送邮件",
                "发送邮件并获取投递回执",
                "发邮件|发送邮件|邮件通知",
                IntentKind.ACTION,
                "mail.receipt",
                "context.mail.messageId",
                List.of("recipient", "messageId", "deliveryStatus"),
                List.of("recipient", "body"),
                text
        );
        addIfMatches(
                intents,
                "intent.code",
                "编写代码",
                "产出可编译、可运行的代码工件",
                "写代码|编写代码|生成代码|实现代码",
                IntentKind.ACTION,
                "code.artifact",
                "context.code.diff",
                List.of("artifactPath", "compileResult"),
                List.of("language", "framework"),
                text
        );
        addIfMatches(
                intents,
                "intent.query",
                "查询数据",
                "查询外部数据并得到结果集",
                "数据库|查询|sql|报表数据",
                IntentKind.CONTEXT_ACQUISITION,
                "query.result",
                "context.query.rows",
                List.of("sql", "rows"),
                List.of("datasource"),
                text
        );
        addIfMatches(
                intents,
                "intent.research",
                "检索资料",
                "检索网页或外部资料并形成来源列表",
                "搜索|网页|资料|检索",
                IntentKind.CONTEXT_ACQUISITION,
                "source.list",
                "context.sources",
                List.of("url", "summary"),
                List.of("query"),
                text
        );
        addIfMatches(
                intents,
                "intent.verify",
                "验证结果",
                "运行程序或测试并产出验证报告",
                "编译|运行|测试|检测",
                IntentKind.VERIFICATION,
                "execution.report",
                "context.execution.log",
                List.of("exitCode", "log"),
                List.of("command"),
                text
        );

        addIfMatches(
                intents,
                "intent.constraint.tech",
                "技术约束",
                "限定实现或分析使用的技术栈",
                "java|python|spring|vue|react|mysql|redis|postgres",
                IntentKind.CONSTRAINT,
                "constraint.tech",
                "context.constraints.tech",
                List.of("technology", "version"),
                List.of("technology"),
                text
        );
        addIfMatches(
                intents,
                "intent.constraint.time",
                "时间范围约束",
                "限定读取或分析数据的时间范围",
                "2026|20\\d{2}年|q[1-4]|季度|月度|时间段|过去\\d+天",
                IntentKind.CONSTRAINT,
                "constraint.timeRange",
                "context.constraints.timeRange",
                List.of("start", "end"),
                List.of("period"),
                text
        );
        addIfMatches(
                intents,
                "intent.goal.sales_summary",
                "销售数据汇总",
                "在报告中汇总销售数据",
                "销售.*汇总|汇总.*销售|数据汇总",
                IntentKind.GOAL,
                "report.section.sales_summary",
                "context.report.salesSummary",
                List.of("section", "rows"),
                List.of("sales"),
                text
        );
        addIfMatches(
                intents,
                "intent.goal.trend",
                "趋势分析",
                "在报告中分析趋势与变化",
                "趋势|走势|同比|环比|变化分析",
                IntentKind.GOAL,
                "report.section.trend",
                "context.report.trend",
                List.of("section", "trendPoints"),
                List.of("trend"),
                text
        );
        addIfMatches(
                intents,
                "intent.goal.new_plan",
                "新计划",
                "在报告中提出新的行动计划",
                "新计划|制定计划|行动计划|改进方案|建议方案",
                IntentKind.GOAL,
                "report.section.plan",
                "context.report.newPlan",
                List.of("section", "actions"),
                List.of("plan"),
                text
        );
        addIfMatches(
                intents,
                "intent.goal.summary",
                "总结汇报",
                "在报告中形成最终总结",
                "总结|汇报|结论",
                IntentKind.GOAL,
                "report.section.summary",
                "context.report.summary",
                List.of("section", "conclusion"),
                List.of("summary"),
                text
        );

        if (Pattern.compile("变富|财务自由|永远成功|一夜暴富|变得幸福").matcher(text).find()) {
            intents.add(new Intent(
                    "intent.wish",
                    "不可交付意图",
                    "用户输入中存在无法映射到交付凭证的愿望性表达",
                    IntentKind.ACTION,
                    IntentSource.RULE,
                    IntentStatus.WISH,
                    0.3F,
                    null,
                    List.of(),
                    Set.of("wish"),
                    PRIMARY_ID
            ));
        }

        return new IntentSet(PRIMARY_ID, intents);
    }

    private void addIfMatches(
            List<Intent> intents,
            String id,
            String name,
            String description,
            String regex,
            IntentKind kind,
            String deliverableType,
            String proof,
            List<String> acceptance,
            List<String> requiredContextKeys,
            String text
    ) {
        if (!Pattern.compile(regex, Pattern.CASE_INSENSITIVE).matcher(text).find()) {
            return;
        }
        intents.add(new Intent(
                id,
                name,
                description,
                kind,
                IntentSource.RULE,
                IntentStatus.CANDIDATE,
                0.8F,
                new Deliverable(deliverableType, proof, acceptance),
                requiredContextKeys,
                Set.of("rule", "deliverable"),
                PRIMARY_ID
        ));
    }

    private String requestText(PlanRequest request) {
        StringBuilder text = new StringBuilder();
        text.append(request.masterGoal()).append(' ');
        for (Map.Entry<String, Object> entry : request.inputs().entrySet()) {
            text.append(entry.getKey()).append(' ').append(entry.getValue()).append(' ');
        }
        return text.toString().toLowerCase(Locale.ROOT);
    }

    private ReportContract contract(Map<String, Object> context) {
        Object raw = context == null ? null : context.get(ReportContract.CONTEXT_KEY);
        return raw instanceof ReportContract contract ? contract : ReportContract.defaults();
    }

    private List<String> acceptanceCriteria(ReportContract contract) {
        List<String> criteria = new ArrayList<>();
        criteria.add("reportValidation.passed=true");
        for (String point : contract.requiredPoints()) {
            criteria.add("覆盖:" + point);
        }
        for (String key : contract.requiredEvidenceKeys()) {
            criteria.add("证据:" + key);
        }
        return List.copyOf(criteria);
    }
}
