package tech.kayys.aqli.cli.commands;

import java.util.Objects;
import java.util.function.Consumer;

import tech.kayys.aqli.cli.util.PluginAvailabilityChecker;
import tech.kayys.aqli.sdk.exception.SdkException;
import tech.kayys.aqli.sdk.runtime.AqliRuntime;
import tech.kayys.aqli.spi.inference.InferenceRequest;
import tech.kayys.aqli.spi.inference.InferenceResponse;

/**
 * Handles the non-streaming CLI fallback to the llama.cpp provider.
 */
final class LlamaCppFallbackCliHandler {

    private LlamaCppFallbackCliHandler() {
    }

    static InferenceRequest fallbackRequest(InferenceRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Inference request is required for llama.cpp fallback");
        }
        return request.toBuilder().preferredProvider("llamacpp").build();
    }

    static boolean tryFallbackToLlamaCpp(
            AqliRuntime sdk,
            PluginAvailabilityChecker pluginChecker,
            Throwable cause,
            InferenceRequest request,
            Consumer<InferenceResponse> responseHandler,
            Runnable onSuccess) {
        Objects.requireNonNull(sdk, "sdk");
        Objects.requireNonNull(responseHandler, "responseHandler");
        Objects.requireNonNull(onSuccess, "onSuccess");
        try {
            if (pluginChecker == null || !pluginChecker.hasProvider("llamacpp")) {
                return false;
            }
        } catch (RuntimeException error) {
            System.err.println("Unable to check llama.cpp fallback availability: " + error.getMessage());
            return false;
        }

        System.err.println("Warning: primary provider failed: " + (cause == null ? "unknown" : cause.getMessage()));
        System.err.println("Attempting fallback to provider 'llamacpp' (llama.cpp)...");
        try {
            responseHandler.accept(sdk.createCompletion(fallbackRequest(request)));
            onSuccess.run();
            return true;
        } catch (SdkException | RuntimeException fallbackError) {
            System.err.println("Fallback to 'llamacpp' failed: " + fallbackError.getMessage());
            return false;
        }
    }
}
