package tech.kayys.aqli.cli.commands;

import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import io.smallrye.mutiny.Multi;
import tech.kayys.aqli.audio.output.LivePcmAudioPlayer;
import tech.kayys.aqli.audio.output.StreamingAudioChunkRouter;
import tech.kayys.aqli.audio.output.StreamingAudioOutputSession;
import tech.kayys.aqli.cli.chat.ChatUIRenderer;
import tech.kayys.aqli.cli.commands.audio.AudioRunStatsRenderer;
import tech.kayys.aqli.cli.commands.stream.RunStreamChunkHandler;
import tech.kayys.aqli.cli.commands.stream.RunStreamExecutionCoordinator;
import tech.kayys.aqli.cli.commands.stream.RunStreamMetrics;
import tech.kayys.aqli.cli.util.PluginAvailabilityChecker;
import tech.kayys.aqli.sdk.runtime.AqliRuntime;
import tech.kayys.aqli.spi.inference.InferenceRequest;
import tech.kayys.aqli.spi.inference.StreamingInferenceChunk;

/**
 * Adapts the shared stream lifecycle to the {@code run} command's CLI output.
 */
final class RunStreamCliHandler {

    record Options(
            InferenceRequest request,
            String modelId,
            String format,
            String providerId,
            String localPath,
            boolean jsonSse,
            boolean liveAudio,
            boolean hideStats,
            boolean noBanner) {

        Options {
            Objects.requireNonNull(request, "request");
        }
    }

    record Callbacks(
            UnaryOperator<InferenceRequest> fallbackRequest,
            Function<Map<String, Object>, Map<String, Object>> executionRouteMetadata,
            Consumer<String> printSseDelta,
            Runnable printSseFinal,
            Consumer<Throwable> printProviderHint) {

        Callbacks {
            Objects.requireNonNull(fallbackRequest, "fallbackRequest");
            Objects.requireNonNull(executionRouteMetadata, "executionRouteMetadata");
            Objects.requireNonNull(printSseDelta, "printSseDelta");
            Objects.requireNonNull(printSseFinal, "printSseFinal");
            Objects.requireNonNull(printProviderHint, "printProviderHint");
        }
    }

    private final AqliRuntime sdk;
    private final PluginAvailabilityChecker pluginChecker;
    private final ChatUIRenderer uiRenderer;
    private final MediaOutputCliHandler mediaOutputHandler;

    RunStreamCliHandler(
            AqliRuntime sdk,
            PluginAvailabilityChecker pluginChecker,
            ChatUIRenderer uiRenderer,
            MediaOutputCliHandler mediaOutputHandler) {
        this.sdk = Objects.requireNonNull(sdk, "sdk");
        this.pluginChecker = pluginChecker;
        this.uiRenderer = Objects.requireNonNull(uiRenderer, "uiRenderer");
        this.mediaOutputHandler = Objects.requireNonNull(mediaOutputHandler, "mediaOutputHandler");
    }

    RunStreamExecutionCoordinator.Result execute(Options options, Callbacks callbacks) {
        Objects.requireNonNull(options, "options");
        Objects.requireNonNull(callbacks, "callbacks");
        ByteArrayOutputStream imageBuffer = new ByteArrayOutputStream();
        StreamingAudioOutputSession audioOutput = new StreamingAudioOutputSession();
        LivePcmAudioPlayer liveAudioSink = new LivePcmAudioPlayer(options.liveAudio());
        AtomicReference<Map<String, Object>> metricsRef = new AtomicReference<>();
        AtomicInteger tokenCount = new AtomicInteger();
        AtomicLong firstTokenTime = new AtomicLong();
        AtomicLong lastTokenTime = new AtomicLong();
        StreamingAudioChunkRouter audioChunkRouter = new StreamingAudioChunkRouter(
                audioOutput, mediaOutputHandler::resolveAudioOutputPath, liveAudioSink::write);
        RunStreamChunkHandler chunkHandler = new RunStreamChunkHandler(
                imageBuffer,
                chunk -> audioChunkRouter.accept(chunk.getDelta(), chunk.metadata()),
                delta -> {
                    if (options.jsonSse()) {
                        callbacks.printSseDelta().accept(delta);
                    } else {
                        System.out.print(delta);
                        System.out.flush();
                    }
                },
                delta -> {
                    if (!options.jsonSse()) {
                        System.out.print("\r" + ChatUIRenderer.CYAN + delta + ChatUIRenderer.RESET + "  ");
                        System.out.flush();
                    }
                },
                metricsRef::set,
                tokenCount,
                firstTokenTime,
                lastTokenTime);

        long streamStartTime = System.currentTimeMillis();
        Multi<StreamingInferenceChunk> stream;
        try {
            stream = sdk.streamCompletion(options.request());
        } catch (RuntimeException | Error streamCreationFailure) {
            liveAudioSink.close();
            MediaOutputCliHandler.closeAudioOutputQuietly(audioOutput);
            throw streamCreationFailure;
        }
        if (stream == null) {
            System.err.println("Error: No provider available to handle inference for model '" + options.modelId()
                    + "' (format: " + options.format() + ", provider: " + options.providerId() + ").");
            liveAudioSink.close();
            MediaOutputCliHandler.closeAudioOutputQuietly(audioOutput);
            return new RunStreamExecutionCoordinator.Result(true);
        }

        return new RunStreamExecutionCoordinator().execute(
                stream,
                () -> sdk.streamCompletion(callbacks.fallbackRequest().apply(options.request())),
                () -> pluginChecker != null && pluginChecker.hasProvider("llamacpp"),
                chunkHandler::accept,
                () -> {
                    liveAudioSink.close();
                    long duration = RunStreamMetrics.durationMillis(
                            streamStartTime, System.currentTimeMillis(), lastTokenTime);
                    mediaOutputHandler.handleOutputs(imageBuffer, audioOutput, metricsRef.get());
                    double tps = tokenCount.get() / (Math.max(1, duration) / 1000.0);
                    Double ttftMs = RunStreamMetrics.ttftMillis(
                            metricsRef.get(), streamStartTime, firstTokenTime);
                    Map<String, Object> streamMetrics = RunStreamMetrics.observedMetrics(
                            callbacks.executionRouteMetadata().apply(metricsRef.get()),
                            tokenCount.get(),
                            duration,
                            ttftMs);
                    RouteBenchmarkProfileCoordinator.record(
                            options.request().getModel(),
                            options.localPath(),
                            streamMetrics,
                            tokenCount.get(),
                            duration,
                            audioOutput.hasOutput(),
                            AudioRunStatsRenderer::isAudioMetadata);
                    if (options.jsonSse()) {
                        callbacks.printSseFinal().run();
                    } else {
                        RunResponseCompletionCoordinator.printStats(
                                uiRenderer,
                                tokenCount.get(),
                                duration,
                                tps,
                                ttftMs,
                                streamMetrics,
                                audioOutput.hasOutput(),
                                options.hideStats(),
                                false,
                                options.noBanner());
                    }
                },
                error -> {
                    liveAudioSink.close();
                    MediaOutputCliHandler.closeAudioOutputQuietly(audioOutput);
                    uiRenderer.printError(error == null ? "Stream failed" : error.getMessage(), false);
                    callbacks.printProviderHint().accept(error);
                },
                () -> {
                    liveAudioSink.close();
                    MediaOutputCliHandler.closeAudioOutputQuietly(audioOutput);
                },
                error -> {
                    System.err.println("Warning: stream provider failed: "
                            + (error == null ? "unknown" : error.getMessage()));
                    System.err.println(
                            "Attempting streaming fallback to provider 'llamacpp' (llama.cpp)...");
                });
    }
}
