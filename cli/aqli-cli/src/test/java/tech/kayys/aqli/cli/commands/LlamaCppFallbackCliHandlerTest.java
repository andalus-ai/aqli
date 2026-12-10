package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import tech.kayys.aqli.cli.util.PluginAvailabilityChecker;
import tech.kayys.aqli.sdk.exception.SdkException;
import tech.kayys.aqli.sdk.runtime.AqliRuntime;
import tech.kayys.aqli.spi.inference.InferenceRequest;
import tech.kayys.aqli.spi.inference.InferenceResponse;

class LlamaCppFallbackCliHandlerTest {

    @Test
    void fallbackRequestOverridesOnlyThePreferredProvider() {
        InferenceRequest original = InferenceRequest.builder()
                .requestId("fallback-request")
                .model("model.gguf")
                .prompt("hello")
                .preferredProvider("native")
                .parameter("temperature", 0.4)
                .metadata("origin", "run-command-test")
                .streaming(true)
                .build();

        InferenceRequest fallback = LlamaCppFallbackCliHandler.fallbackRequest(original);

        assertEquals("llamacpp", fallback.getPreferredProvider().orElseThrow());
        assertEquals(original.getRequestId(), fallback.getRequestId());
        assertEquals(original.getModel(), fallback.getModel());
        assertEquals(original.getMessages(), fallback.getMessages());
        assertEquals(original.getParameters(), fallback.getParameters());
        assertEquals(original.getMetadata(), fallback.getMetadata());
        assertEquals(original.isStreaming(), fallback.isStreaming());
        assertEquals("native", original.getPreferredProvider().orElseThrow());
    }

    @Test
    void executesFallbackWhenTheProviderIsAvailable() throws Exception {
        AqliRuntime sdk = mock(AqliRuntime.class);
        PluginAvailabilityChecker pluginChecker = mock(PluginAvailabilityChecker.class);
        InferenceRequest request = InferenceRequest.builder().model("model").prompt("hello").build();
        InferenceResponse response = mock(InferenceResponse.class);
        AtomicReference<InferenceResponse> presentedResponse = new AtomicReference<>();
        AtomicInteger successCount = new AtomicInteger();
        when(pluginChecker.hasProvider("llamacpp")).thenReturn(true);
        when(sdk.createCompletion(any(InferenceRequest.class))).thenReturn(response);

        boolean handled = LlamaCppFallbackCliHandler.tryFallbackToLlamaCpp(
                sdk, pluginChecker, new IllegalStateException("primary failed"), request,
                presentedResponse::set, successCount::incrementAndGet);

        assertTrue(handled);
        assertSame(response, presentedResponse.get());
        assertEquals(1, successCount.get());
        verify(sdk).createCompletion(any(InferenceRequest.class));
    }

    @Test
    void skipsFallbackWhenLlamaCppIsUnavailable() throws Exception {
        AqliRuntime sdk = mock(AqliRuntime.class);
        PluginAvailabilityChecker pluginChecker = mock(PluginAvailabilityChecker.class);
        when(pluginChecker.hasProvider("llamacpp")).thenReturn(false);

        boolean handled = LlamaCppFallbackCliHandler.tryFallbackToLlamaCpp(
                sdk, pluginChecker, new IllegalStateException("primary failed"),
                InferenceRequest.builder().model("model").prompt("hello").build(),
                response -> { }, () -> { });

        assertFalse(handled);
        verify(sdk, never()).createCompletion(any(InferenceRequest.class));
    }

    @Test
    void reportsFallbackFailureWithoutRunningSuccessCallback() throws Exception {
        AqliRuntime sdk = mock(AqliRuntime.class);
        PluginAvailabilityChecker pluginChecker = mock(PluginAvailabilityChecker.class);
        AtomicInteger successCount = new AtomicInteger();
        when(pluginChecker.hasProvider("llamacpp")).thenReturn(true);
        when(sdk.createCompletion(any(InferenceRequest.class))).thenThrow(new SdkException("fallback failed"));

        boolean handled = LlamaCppFallbackCliHandler.tryFallbackToLlamaCpp(
                sdk, pluginChecker, new IllegalStateException("primary failed"),
                InferenceRequest.builder().model("model").prompt("hello").build(),
                response -> { }, successCount::incrementAndGet);

        assertFalse(handled);
        assertEquals(0, successCount.get());
    }

    @Test
    void rejectsMissingFallbackRequest() {
        assertThrows(IllegalArgumentException.class, () -> LlamaCppFallbackCliHandler.fallbackRequest(null));
    }
}
