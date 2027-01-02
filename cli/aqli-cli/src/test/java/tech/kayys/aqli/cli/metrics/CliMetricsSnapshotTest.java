package tech.kayys.aqli.cli.metrics;

import java.util.Map;

import org.junit.jupiter.api.Test;
import tech.kayys.aqli.cli.chat.ChatUIRenderer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CliMetricsSnapshotTest {

    @Test
    void computesDerivedMetricsAndFormatsCompactSummaryTableAndMap() {
        CliMetricsSnapshot snapshot = new CliMetricsSnapshot(
                "gguf", "metal", 100, 50, 250.0, 200.0, 1000.0, 210.0, 1250.0);

        assertEquals(150, snapshot.totalTokens());
        assertEquals(40.0, snapshot.tokensPerSecond(), 1.0e-6);
        assertEquals(500.0, snapshot.prefillTokensPerSecond(), 1.0e-6);
        assertEquals(50.0, snapshot.decodeTokensPerSecond(), 1.0e-6);
        assertEquals(20.0, snapshot.tpotMs(), 1.0e-6);

        String summary = snapshot.toCompactSummary();
        assertTrue(summary.contains("100 in / 50 out"));
        assertTrue(summary.contains("40.00 t/s"));
        assertTrue(summary.contains("TTFT 210.0 ms"));
        assertTrue(summary.contains("TPOT 20.0 ms/tok"));
        assertTrue(summary.contains("backend=metal"));

        String table = snapshot.toDiagnosticTable();
        assertTrue(table.contains("Performance Metrics:"));
        assertTrue(table.contains("backend"));
        assertTrue(table.contains("prefill"));
        assertTrue(table.contains("decode"));

        Map<String, Object> map = snapshot.toMap();
        assertEquals(150, map.get("totalTokens"));
        assertEquals("metal", map.get("backend"));
        assertEquals(50.0, (double) map.get("decodeTokensPerSecond"), 1.0e-6);
    }

    @Test
    void handlesZeroDurationAndMissingOptionalFieldsSafely() {
        CliMetricsSnapshot snapshot = new CliMetricsSnapshot(
                null, null, null, 0, null, null, null, null, 0.0);

        assertNull(snapshot.totalTokens());
        assertEquals(0.0, snapshot.tokensPerSecond());
        assertNull(snapshot.prefillTokensPerSecond());
        assertNull(snapshot.decodeTokensPerSecond());
        assertNull(snapshot.tpotMs());
        assertEquals("0 out | 0.00s", snapshot.toCompactSummary());
        assertFalse(snapshot.toMap().containsKey("totalTokens"));
    }

    @Test
    void formatsCompactSummaryConsistentlyAcrossLocales() {
        CliMetricsSnapshot s = new CliMetricsSnapshot(
                "local", "cpu", 10, 5, null, null, null, 12.5, 500.0);
        assertEquals("10 in / 5 out | 0.50s | 10.00 t/s | TTFT 12.5 ms | TPOT 100.0 ms/tok | backend=cpu",
                s.toCompactSummary());
    }
}
