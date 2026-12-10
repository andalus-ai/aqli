package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.smallrye.mutiny.Multi;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import tech.kayys.aqli.cli.chat.ChatUIRenderer;
import tech.kayys.aqli.cli.util.PluginAvailabilityChecker;
import tech.kayys.aqli.sdk.runtime.AqliRuntime;
import tech.kayys.aqli.spi.inference.InferenceRequest;
import tech.kayys.aqli.spi.inference.StreamingInferenceChunk;

class RunStreamCliHandlerTest {

    @Test
    void completesSseStreamAndInvokesFinalEvent() {
        AqliRuntime sdk = mock(AqliRuntime.class);
        PluginAvailabilityChecker pluginChecker = mock(PluginAvailabilityChecker.class);
        ChatUIRenderer uiRenderer = mock(ChatUIRenderer.class);
        InferenceRequest request = InferenceRequest.builder()
                .model("test-model")
                .streaming(true)
                .build();
        when(sdk.streamCompletion(request))
                .thenReturn(Multi.<StreamingInferenceChunk>createFrom().empty());

        AtomicInteger finalEvents = new AtomicInteger();
        MediaOutputCliHandler mediaOutput = new MediaOutputCliHandler(
                null,
                null,
                MediaOutputCliHandler::audioDefaultExtension,
                (path, metadata) -> { },
                (path, metadata) -> { });
        RunStreamCliHandler handler =
                new RunStreamCliHandler(sdk, pluginChecker, uiRenderer, mediaOutput);

        var result = handler.execute(
                new RunStreamCliHandler.Options(
                        request, "test-model", "gguf", "gguf", null,
                        true, false, true, false),
                new RunStreamCliHandler.Callbacks(
                        fallback -> fallback,
                        ignored -> Map.of("audio", "present"),
                        delta -> { },
                        finalEvents::incrementAndGet,
                        error -> { }));

        assertFalse(result.failed());
        assertEquals(1, finalEvents.get());
    }

    @Test
    void retriesPrimaryStreamFailureThroughTheFallbackRequest() {
        AqliRuntime sdk = mock(AqliRuntime.class);
        PluginAvailabilityChecker pluginChecker = mock(PluginAvailabilityChecker.class);
        ChatUIRenderer uiRenderer = mock(ChatUIRenderer.class);
        InferenceRequest request = InferenceRequest.builder()
                .model("test-model")
                .streaming(true)
                .build();
        InferenceRequest fallbackRequest = InferenceRequest.builder()
                .model("test-model")
                .preferredProvider("llamacpp")
                .streaming(true)
                .build();
        when(sdk.streamCompletion(request))
                .thenReturn(Multi.<StreamingInferenceChunk>createFrom()
                        .failure(new IllegalStateException("primary failed")));
        when(sdk.streamCompletion(fallbackRequest))
                .thenReturn(Multi.<StreamingInferenceChunk>createFrom().empty());
        when(pluginChecker.hasProvider("llamacpp")).thenReturn(true);

        AtomicInteger finalEvents = new AtomicInteger();
        MediaOutputCliHandler mediaOutput = new MediaOutputCliHandler(
                null,
                null,
                MediaOutputCliHandler::audioDefaultExtension,
                (path, metadata) -> { },
                (path, metadata) -> { });
        RunStreamCliHandler handler =
                new RunStreamCliHandler(sdk, pluginChecker, uiRenderer, mediaOutput);

        var result = handler.execute(
                new RunStreamCliHandler.Options(
                        request, "test-model", "gguf", "gguf", null,
                        true, false, true, false),
                new RunStreamCliHandler.Callbacks(
                        ignored -> fallbackRequest,
                        ignored -> Map.of("audio", "present"),
                        delta -> { },
                        finalEvents::incrementAndGet,
                        error -> { }));

        assertFalse(result.failed());
        assertEquals(1, finalEvents.get());
        verify(sdk).streamCompletion(fallbackRequest);
    }
}
