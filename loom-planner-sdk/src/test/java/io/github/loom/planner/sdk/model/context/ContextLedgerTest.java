package io.github.loom.planner.sdk.model.context;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContextLedgerTest {

    @Test
    void shouldStoreLedgerInContextAndWriteSixLayers() {
        Map<String, Object> context = new LinkedHashMap<>();
        ContextLedger ledger = ContextLedger.getOrCreate(context);

        assertSame(ledger, ContextLedger.getOrCreate(context));
        assertTrueSame(ledger, ContextLedger.from(context));

        ledger.recordInteraction("goal", "分析销售数据", "user");
        ledger.recordIntent("contract", "销售分析报告", "default");
        ledger.recordCognition("cognition", "设定分析视角", "QuickRulePlanner");
        ledger.recordPlanning("root.plan", "六步计划", "MainPlanner");
        ledger.recordExecution("tool.db", "查询结果", "db-tool", true);
        ledger.recordResource("evidence.1", "销售额增长", "db-tool", 0.9F, List.of("e1"));

        assertEquals(6, ledger.size());
        assertEquals(1, ledger.byLayer(ContextLayer.INTERACTION).size());
        assertEquals(1, ledger.byLayer(ContextLayer.INTENT).size());
        assertEquals(1, ledger.byLayer(ContextLayer.COGNITION).size());
        assertEquals(1, ledger.byLayer(ContextLayer.PLANNING).size());
        assertEquals(1, ledger.byLayer(ContextLayer.EXECUTION).size());
        assertEquals(1, ledger.byLayer(ContextLayer.RESOURCE).size());
        assertNotNull(ledger.find(ContextLayer.RESOURCE, "evidence.1"));
    }

    @Test
    void shouldUpsertByLayerAndKey() {
        ContextLedger ledger = new ContextLedger();

        ledger.recordPlanning("root.plan", "第一版", "MainPlanner");
        ledger.recordPlanning("root.plan", "第二版", "MainPlanner");

        assertEquals(1, ledger.byLayer(ContextLayer.PLANNING).size());
        assertEquals("第二版", ledger.find(ContextLayer.PLANNING, "root.plan").content());
    }

    @Test
    void shouldManageRuntimeStateWithoutHiddenKeys() {
        ContextLedger ledger = new ContextLedger();

        ledger.setFlag("plan-1", "templateExpanded", true);
        assertTrue(ledger.isFlag("plan-1", "templateExpanded"));
        assertTrue(ledger.clearFlag("plan-1", "templateExpanded"));
        assertTrue(!ledger.isFlag("plan-1", "templateExpanded"));

        ledger.addFailure("boom");
        assertEquals(List.of("boom"), ledger.failureHistory());

        ledger.addRecentOutput("a");
        ledger.addRecentOutput("b");
        assertEquals(List.of("a", "b"), ledger.recentOutputs());
    }

    @Test
    void shouldReturnImmutableSnapshot() {
        ContextLedger ledger = new ContextLedger();
        ledger.recordInteraction("goal", "目标", "user");

        List<ContextEntry> snapshot = ledger.all();

        assertThrows(UnsupportedOperationException.class, () -> snapshot.add(
                new ContextEntry(null, ContextLayer.INTENT, "k", "v", "s", 1.0F, null, null, null)
        ));
    }

    private void assertTrueSame(Object expected, Object actual) {
        assertSame(expected, actual);
    }
}
