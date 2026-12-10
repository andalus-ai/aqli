package tech.kayys.aqli.cli.commands.stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.Test;

class RunStreamMetricsTest {

    @Test
    void metadataTtftTakesPrecedenceOverObservedFirstTokenTime() {
        assertEquals(
                12.5,
                RunStreamMetrics.ttftMillis(
                        Map.of("bench.ttft_ms", "12.5"),
                        100L,
                        new AtomicLong(150L)));
    }

    @Test
    void derivesTtftFromFirstTokenWhenMetadataIsAbsent() {
        assertEquals(50.0, RunStreamMetrics.ttftMillis(null, 100L, new AtomicLong(150L)));
        assertNull(RunStreamMetrics.ttftMillis(null, 100L, new AtomicLong(99L)));
    }

    @Test
    void calculatesMissingStreamMetricsWithoutOverwritingProviderMetrics() {
        Map<String, Object> metrics = RunStreamMetrics.observedMetrics(
                Map.of("bench.generation_tps", 99.0, "source", "provider"),
                5,
                2_000L,
                500.0);

        assertEquals(5, metrics.get("tokens.output"));
        assertEquals(99.0, metrics.get("bench.generation_tps"));
        assertEquals(500.0, metrics.get("bench.ttft_ms"));
        assertEquals(375.0, metrics.get("bench.tpot_ms"));
        assertEquals("provider", metrics.get("source"));
    }

    @Test
    void usesLastTokenTimeWhenAvailableAndCompletionTimeOtherwise() {
        assertEquals(80L, RunStreamMetrics.durationMillis(100L, 300L, new AtomicLong(180L)));
        assertEquals(200L, RunStreamMetrics.durationMillis(100L, 300L, new AtomicLong(0L)));
    }
}
