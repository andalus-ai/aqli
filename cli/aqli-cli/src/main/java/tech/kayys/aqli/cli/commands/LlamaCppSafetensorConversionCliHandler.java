package tech.kayys.aqli.cli.commands;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Adapts local Safetensors conversion for the CLI's llama.cpp route.
 */
final class LlamaCppSafetensorConversionCliHandler {

    @FunctionalInterface
    interface Converter {
        Path convert(Path checkpoint, String requestedType, Consumer<String> progress) throws Exception;
    }

    private LlamaCppSafetensorConversionCliHandler() {
    }

    static Optional<Path> convert(Path checkpoint, String requestedType, boolean quiet) {
        return convert(checkpoint, requestedType, quiet, (source, type, progress) -> {
            LocalSafetensorGgufConverter.Config config = LocalSafetensorGgufConverter.resolveConfig(
                    System.getenv(), System.getProperties(), Path.of(System.getProperty("user.home")));
            return LocalSafetensorGgufConverter.convert(source, type, config, progress).gguf();
        }, System.err::println, System.err::println);
    }

    static Optional<Path> convert(
            Path checkpoint,
            String requestedType,
            boolean quiet,
            Converter converter,
            Consumer<String> progressOutput,
            Consumer<String> errorOutput) {
        Objects.requireNonNull(checkpoint, "checkpoint");
        Objects.requireNonNull(converter, "converter");
        Objects.requireNonNull(progressOutput, "progressOutput");
        Objects.requireNonNull(errorOutput, "errorOutput");

        try {
            Path converted = converter.convert(
                    checkpoint,
                    requestedType,
                    line -> {
                        if (!quiet) {
                            progressOutput.accept(line);
                        }
                    });
            return Optional.of(Objects.requireNonNull(converted, "converter returned no GGUF path"));
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            errorOutput.accept("Error: GGUF conversion for --llamacpp was interrupted");
            return Optional.empty();
        } catch (Exception error) {
            errorOutput.accept(
                    "Error: --llamacpp needs a GGUF, and converting this safetensors checkpoint failed: "
                            + error.getMessage());
            return Optional.empty();
        }
    }
}
