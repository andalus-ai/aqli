package tech.kayys.aqli.cli.commands;

import java.io.IOException;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Coordinates the existing local Safetensors-to-GGUF conversion implementation.
 *
 * <p>Conversion configuration and output-type precedence live here; the caller remains
 * responsible for updating the run request and deciding whether conversion is required.</p>
 */
final class SafetensorGgufConversionCoordinator {

    private SafetensorGgufConversionCoordinator() {
    }

    static Path convert(
            Path checkpoint,
            String quantization,
            String outputType,
            Consumer<String> progress) throws IOException, InterruptedException {
        LocalSafetensorGgufConverter.Config config = LocalSafetensorGgufConverter.resolveConfig(
                System.getenv(),
                System.getProperties(),
                Path.of(System.getProperty("user.home")));
        LocalSafetensorGgufConverter.Result result = LocalSafetensorGgufConverter.convert(
                checkpoint, requestedOutputType(quantization, outputType), config, progress);
        return result.gguf();
    }

    static String requestedOutputType(String quantization, String outputType) {
        return quantization != null && !quantization.isBlank() ? quantization : outputType;
    }
}
