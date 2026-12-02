package tech.kayys.aqli.cli.commands.run.stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

class RunStreamMetricsTest {

    @Test
    void readsNumericAndStringMetadataValues() {
        assertEquals(12.5, RunStreamMetrics.metadataDouble(Map.of("metric", 12.5), "metric"), 0.0001);
        assertEquals(12.5, RunStreamMetrics.metadataDouble(Map.of("metric", " 12.5 "), "metric"), 0.0001);
        assertNull(RunStreamMetrics.metadataDouble(Map.of("metric", "not-a-number"), "metric"));
        assertNull(RunStreamMetrics.metadataDouble(Map.of(), "metric"));
        assertNull(RunStreamMetrics.metadataDouble(null, "metric"));
    }

    @Test
    void metadataTimeToFirstTokenTakesPrecedenceOverObservedTimestamp() {
        assertEquals(
                7.0,
                RunStreamMetrics.timeToFirstTokenMillis(
                        Map.of("bench.ttft_ms", 7), 100, new AtomicLong(180)),
                0.0001);
    }

    @Test
    void derivesTimeToFirstTokenFromFirstObservedToken() {
        assertEquals(
                80.0,
                RunStreamMetrics.timeToFirstTokenMillis(Map.of(), 100, new AtomicLong(180)),
                0.0001);
        assertNull(RunStreamMetrics.timeToFirstTokenMillis(Map.of(), 100, new AtomicLong(0)));
        assertNull(RunStreamMetrics.timeToFirstTokenMillis(Map.of(), 100, new AtomicLong(99)));
        assertNull(RunStreamMetrics.timeToFirstTokenMillis(Map.of(), 100, null));
    }

    @Test
    void derivesThroughputAndInterTokenLatencyWithoutMutatingInput() {
        Map<String, Object> original = new LinkedHashMap<>();
        original.put("origin", "test");

        Map<String, Object> observed = RunStreamMetrics.observedStreamMetrics(original, 4, 2_000, 500.0);

        assertEquals("test", observed.get("origin"));
        assertEquals(4, observed.get("tokens.output"));
        assertEquals(2.0, (Double) observed.get("bench.generation_tps"), 0.0001);
        assertEquals(500.0, (Double) observed.get("bench.ttft_ms"), 0.0001);
        assertEquals(500.0, (Double) observed.get("bench.tpot_ms"), 0.0001);
        assertFalse(original.containsKey("tokens.output"));
    }

    @Test
    void preservesExistingMetricValues() {
        Map<String, Object> original = Map.of(
                "tokens.output", 9,
                "bench.generation_tps", 3.0,
                "bench.ttft_ms", 20.0,
                "bench.tpot_ms", 2.0);

        Map<String, Object> observed = RunStreamMetrics.observedStreamMetrics(original, 4, 2_000, 500.0);

        assertEquals(9, observed.get("tokens.output"));
        assertEquals(3.0, (Double) observed.get("bench.generation_tps"), 0.0001);
        assertEquals(20.0, (Double) observed.get("bench.ttft_ms"), 0.0001);
        assertEquals(2.0, (Double) observed.get("bench.tpot_ms"), 0.0001);
    }

    @Test
    void recordsTimeToFirstTokenWhenNoOutputTokensWereObserved() {
        Map<String, Object> observed = RunStreamMetrics.observedStreamMetrics(Map.of(), 0, 100, 25.0);

        assertEquals(25.0, (Double) observed.get("bench.ttft_ms"), 0.0001);
        assertFalse(observed.containsKey("tokens.output"));
        assertFalse(observed.containsKey("bench.generation_tps"));
    }

    @Test
    void usesLastTokenTimeWhenAvailableAndCompletionTimeOtherwise() {
        assertEquals(750L,
                RunStreamMetrics.observedStreamDurationMillis(100, 1_000, new AtomicLong(850)));
        assertEquals(900L,
                RunStreamMetrics.observedStreamDurationMillis(100, 1_000, new AtomicLong(0)));
        assertEquals(1L,
                RunStreamMetrics.observedStreamDurationMillis(100, 50, new AtomicLong(0)));
        assertTrue(RunStreamMetrics.observedStreamDurationMillis(100, 50, null) > 0);
    }
}
