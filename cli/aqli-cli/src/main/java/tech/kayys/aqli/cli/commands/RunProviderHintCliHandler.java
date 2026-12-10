package tech.kayys.aqli.cli.commands;

import java.io.PrintStream;
import java.util.Locale;
import java.util.Objects;

/** Renders provider compatibility and quota hints for {@code aqli run}. */
final class RunProviderHintCliHandler {

    private RunProviderHintCliHandler() {
    }

    static void printCompatibilityHint(String providerId, String modelId, PrintStream error) {
        Objects.requireNonNull(error, "error");
        if (providerId == null || modelId == null) {
            return;
        }
        String provider = providerId.toLowerCase(Locale.ROOT);
        String model = modelId.toLowerCase(Locale.ROOT);
        if ("safetensor".equals(provider) && (model.contains("vlm") || model.contains("vision"))) {
            error.println("Hint: 'safetensor' provider is text-oriented; VLM models may fail.");
        } else if ("llamacpp".equals(provider) && !model.endsWith(".gguf")) {
            error.println("Hint: 'llamacpp' works best with GGUF models.");
        }
    }

    static void printProviderHintFromError(Throwable throwable, PrintStream error) {
        Objects.requireNonNull(throwable, "throwable");
        Objects.requireNonNull(error, "error");
        String detail = throwable.getMessage() == null ? "" : throwable.getMessage().toLowerCase(Locale.ROOT);
        if (detail.contains("429") || detail.contains("quota")) {
            error.println("Hint: Provider quota reached. Wait or switch provider.");
        }
    }
}
