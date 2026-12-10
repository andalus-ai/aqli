package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.junit.jupiter.api.Test;

<<<<<<< HEAD
import tech.kayys.aqli.spi.inference.InferenceResponse;

class RunResponseCompletionCoordinatorTest {

    @Test
    void derivesCompletionMetricsAndFallsBackToTotalTokensWhenOutputCountIsUnavailable() {
        InferenceResponse response = InferenceResponse.builder()
                .tokensUsed(6)
                .durationMs(2_000)
                .build();

        RunResponseCompletionCoordinator.Metrics metrics = RunResponseCompletionCoordinator.metricsFor(
                response, Map.of("bench.ttft_ms", 125.0));

        assertEquals(6, metrics.tokensUsed());
        assertEquals(6, metrics.outputTokens());
        assertEquals(2_000, metrics.durationMs());
        assertEquals(3.0, metrics.tokensPerSecond());
        assertEquals(125.0, metrics.ttftMillis());
    }

    @Test
=======
class RunResponseCompletionCoordinatorTest {

    @Test
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    void audioStatsAreSuppressedForJsonSse() {
        assertAudioStatsSuppressed(true, false);
    }

    @Test
    void audioStatsAreSuppressedWhenBannerIsDisabled() {
        assertAudioStatsSuppressed(false, true);
    }

    private static void assertAudioStatsSuppressed(boolean jsonSse, boolean noBanner) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream original = System.out;
        try {
            System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
            RunResponseCompletionCoordinator.printStats(
                    null, 0, 100, 0.0, null,
                    Map.of("audio", "present"), true, false, jsonSse, noBanner);
        } finally {
            System.setOut(original);
        }
        assertEquals("", output.toString(StandardCharsets.UTF_8));
    }
}
