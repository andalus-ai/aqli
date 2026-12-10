package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class RunProviderHintCliHandlerTest {

    @Test
    void rendersSafetensorCompatibilityHintOnlyForVisionModel() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream error = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            RunProviderHintCliHandler.printCompatibilityHint("SAFETENSOR", "vision-model", error);
            RunProviderHintCliHandler.printCompatibilityHint("llamacpp", "model.gguf", error);
        }

        assertEquals(
                "Hint: 'safetensor' provider is text-oriented; VLM models may fail."
                        + System.lineSeparator(),
                bytes.toString(StandardCharsets.UTF_8));
    }

    @Test
    void rendersQuotaHintForProviderErrors() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream error = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            RunProviderHintCliHandler.printProviderHintFromError(
                    new IllegalStateException("HTTP 429 quota exceeded"), error);
        }

        assertEquals(
                "Hint: Provider quota reached. Wait or switch provider." + System.lineSeparator(),
                bytes.toString(StandardCharsets.UTF_8));
    }
}
