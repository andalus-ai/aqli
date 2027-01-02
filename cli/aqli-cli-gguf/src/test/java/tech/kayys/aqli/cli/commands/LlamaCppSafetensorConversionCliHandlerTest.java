package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class LlamaCppSafetensorConversionCliHandlerTest {

    @Test
    void convertsCheckpointAndReturnsTheGeneratedGgufPath() {
        Path checkpoint = Path.of("checkpoint");
        Path gguf = Path.of("converted.gguf");
        List<String> progress = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        Optional<Path> result = LlamaCppSafetensorConversionCliHandler.convert(
                checkpoint,
                "f16",
                false,
                (source, requestedType, progressCallback) -> {
                    assertEquals(checkpoint, source);
                    assertEquals("f16", requestedType);
                    progressCallback.accept("conversion progress");
                    return gguf;
                },
                progress::add,
                errors::add);

        assertEquals(Optional.of(gguf), result);
        assertEquals(List.of("conversion progress"), progress);
        assertTrue(errors.isEmpty());
    }

    @Test
    void suppressesProgressWhenQuietModeIsEnabled() {
        List<String> progress = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        LlamaCppSafetensorConversionCliHandler.convert(
                Path.of("checkpoint"),
                "f16",
                true,
                (source, requestedType, output) -> {
                    output.accept("hidden progress");
                    return Path.of("converted.gguf");
                },
                progress::add,
                errors::add);

        assertTrue(progress.isEmpty());
        assertTrue(errors.isEmpty());
    }

    @Test
    void reportsInterruptedConversionAndRestoresInterruptStatus() {
        List<String> errors = new ArrayList<>();
        try {
            Optional<Path> result = LlamaCppSafetensorConversionCliHandler.convert(
                    Path.of("checkpoint"),
                    "q8_0",
                    true,
                    (source, requestedType, progress) -> {
                        throw new InterruptedException();
                    },
                    ignored -> { },
                    errors::add);

            assertTrue(result.isEmpty());
            assertTrue(Thread.currentThread().isInterrupted());
            assertEquals(List.of("Error: GGUF conversion for --llamacpp was interrupted"), errors);
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void reportsConversionFailuresWithoutReturningAPath() {
        List<String> errors = new ArrayList<>();

        Optional<Path> result = LlamaCppSafetensorConversionCliHandler.convert(
                Path.of("checkpoint"),
                "q4_k_m",
                true,
                (source, requestedType, progress) -> {
                    throw new IllegalArgumentException("unsupported output type");
                },
                ignored -> { },
                errors::add);

        assertFalse(result.isPresent());
        assertEquals(
                List.of("Error: --llamacpp needs a GGUF, and converting this safetensors checkpoint failed: "
                        + "unsupported output type"),
                errors);
    }
}
