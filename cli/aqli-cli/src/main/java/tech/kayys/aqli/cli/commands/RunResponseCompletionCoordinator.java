package tech.kayys.aqli.cli.commands;

import java.util.Map;

import tech.kayys.aqli.cli.chat.ChatUIRenderer;
import tech.kayys.aqli.cli.commands.audio.AudioRunStatsRenderer;
<<<<<<< HEAD
import tech.kayys.aqli.cli.commands.stream.RunStreamMetrics;
import tech.kayys.aqli.spi.inference.InferenceResponse;

/** Coordinates the non-streaming and streaming completion side effects for {@code run}. */
final class RunResponseCompletionCoordinator {
    record Metrics(int tokensUsed, int outputTokens, long durationMs, double tokensPerSecond, Double ttftMillis) {
    }

    private RunResponseCompletionCoordinator() {
    }

    static Metrics metricsFor(InferenceResponse response, Map<String, Object> metadata) {
        double seconds = Math.max(response.getDurationMs() / 1000.0, 0.001);
        int outputTokens = response.getOutputTokens() > 0
                ? response.getOutputTokens()
                : response.getTokensUsed();
        return new Metrics(
                response.getTokensUsed(),
                outputTokens,
                response.getDurationMs(),
                response.getTokensUsed() / seconds,
                RunStreamMetrics.ttftMillis(metadata));
    }

    static void completeResponse(
            ChatUIRenderer uiRenderer,
            InferenceResponse response,
            Map<String, Object> metadata,
            boolean suppressStats,
            boolean jsonSse,
            boolean noBanner) {
        Metrics metrics = metricsFor(response, metadata);
        boolean audioOutput = metadata.containsKey("audio") || AudioRunStatsRenderer.isAudioMetadata(metadata);
        complete(
                uiRenderer,
                response.getModel(),
                metadata,
                metrics.tokensUsed(),
                metrics.outputTokens(),
                metrics.durationMs(),
                metrics.tokensPerSecond(),
                metrics.ttftMillis(),
                audioOutput,
                suppressStats,
                jsonSse,
                noBanner);
    }

=======

/** Coordinates the non-streaming and streaming completion side effects for {@code run}. */
final class RunResponseCompletionCoordinator {
    private RunResponseCompletionCoordinator() {
    }

>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    static void complete(
            ChatUIRenderer uiRenderer,
            String model,
            Map<String, Object> metadata,
            int tokenCount,
            int outputTokens,
            long durationMs,
            double tokensPerSecond,
            Double ttftMillis,
            boolean audioOutput,
            boolean suppressStats,
            boolean jsonSse,
            boolean noBanner) {
        printStats(uiRenderer, tokenCount, durationMs, tokensPerSecond, ttftMillis,
                metadata, audioOutput, suppressStats, jsonSse, noBanner);
        RouteBenchmarkProfileCoordinator.record(
                model,
                model,
                metadata,
                outputTokens,
                durationMs,
                audioOutput,
                AudioRunStatsRenderer::isAudioMetadata);
        RunResponseTelemetryRecorder.record(metadata, outputTokens, durationMs, tokensPerSecond);
    }

    static void printStats(
            ChatUIRenderer uiRenderer,
            int tokenCount,
            long durationMs,
            double tokensPerSecond,
            Double ttftMillis,
            Map<String, Object> metadata,
            boolean audioOutput,
            boolean suppressStats,
            boolean jsonSse,
            boolean noBanner) {
        if (audioOutput || AudioRunStatsRenderer.isAudioMetadata(metadata)) {
            if (jsonSse || noBanner) {
                return;
            }
            AudioRunStatsRenderer.render(metadata, durationMs).ifPresent(line ->
                    System.out.println(ChatUIRenderer.DIM + line + ChatUIRenderer.RESET));
            return;
        }
        uiRenderer.printStats(tokenCount, durationMs / 1000.0, tokensPerSecond, ttftMillis, suppressStats);
        uiRenderer.printBenchmarks(metadata, suppressStats);
    }
}
