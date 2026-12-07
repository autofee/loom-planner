package io.github.loom.planner.core.report;

import io.github.loom.planner.sdk.model.context.ContextLedger;
import io.github.loom.planner.sdk.model.report.Evidence;
import io.github.loom.planner.sdk.model.report.EvidenceLedger;
import io.github.loom.planner.sdk.model.report.ReportContract;
import io.github.loom.planner.sdk.model.report.ReportValidation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReportValidatorTest {

    private static final ReportValidator VALIDATOR = new ReportValidator();

    @Test
    void shouldPassWhenClaimsAreSupportedByEvidence() {
        EvidenceLedger ledger = new EvidenceLedger();
        ledger.add(Evidence.state(
                "fetch-sales-tool",
                "salesRows",
                "已获取5条2026Q1销售记录"
        ));
        ReportContract contract = new ReportContract(
                "sales",
                List.of("销售记录"),
                List.of("salesRows"),
                1,
                0.5F,
                0.6F,
                0.8F
        );

        ReportValidation result = VALIDATOR.validate("已获取5条2026Q1销售记录。", contract, ledger);

        assertTrue(result.passed());
        assertEquals(1, result.claimCount());
        assertEquals(1, result.evidenceCount());
        assertEquals(0, result.unsupportedClaimCount());
        assertTrue(result.coverage() >= 0.6F);
        assertTrue(result.issues().isEmpty());
    }

    @Test
    void shouldUseContextLedgerEvidenceBeyondToolEvidence() {
        ContextLedger contextLedger = new ContextLedger();
        contextLedger.recordInteraction("user.goal", "用户要求分析销售数据", "user");

        ReportValidation result = VALIDATOR.validate(
                "用户要求分析销售数据。",
                ReportContract.defaults(),
                null,
                contextLedger
        );

        assertEquals(0, result.unsupportedClaimCount());
        assertTrue(result.evidenceCount() > 0);
    }

    @Test
    void shouldRejectStrongAssertionWithoutEvidence() {
        EvidenceLedger ledger = new EvidenceLedger();
        ledger.add(Evidence.state("file-tool", "status", "文件读取成功"));

        ReportValidation result = VALIDATOR.validate(
                "销售额显著增长。",
                ReportContract.defaults(),
                ledger
        );

        assertFalse(result.passed());
        assertTrue(result.unsupportedClaimCount() > 0);
        assertTrue(result.claims().get(0).flags().contains(ReportValidator.FLAG_STRENGTH_MISMATCH));
        assertTrue(result.issues().stream().anyMatch(issue -> issue.contains("强断言缺少强证据")));
    }

    @Test
    void shouldDetectConflictAndCoverageGap() {
        EvidenceLedger ledger = new EvidenceLedger();
        Evidence first = Evidence.state("db-tool", "revenue", "收入增长18%");
        Evidence second = Evidence.state("web-tool", "revenue", "收入下降12%");
        ledger.add(first);
        ledger.add(second);
        ledger.declareConflict(first.id(), second.id());
        ReportContract contract = new ReportContract(
                "revenue",
                List.of("完整结论"),
                List.of("revenue"),
                1,
                0.5F,
                0.6F,
                0.8F
        );

        ReportValidation result = VALIDATOR.validate("收入增长18%。", contract, ledger);

        assertFalse(result.passed());
        assertEquals(0.0F, result.consistency());
        assertTrue(result.coverage() < 0.6F);
        assertTrue(result.issues().stream().anyMatch(issue -> issue.contains("证据一致性不足")));
        assertTrue(result.issues().stream().anyMatch(issue -> issue.contains("报告契约覆盖不足")));
    }
}
