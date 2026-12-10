package tech.kayys.aqli.cli.commands.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
<<<<<<< HEAD
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
=======

>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
import org.junit.jupiter.api.Test;

import picocli.CommandLine;
import picocli.CommandLine.Command;

/** Verifies quantization option parsing and defaults. */
class QuantizationRunCapabilityTest {

    @Test
    void snapshotsInferenceAndKvCacheQuantization() {
        CommandLine commandLine = commandLine();
        commandLine.parseArgs(
                "--quantize", "awq",
                "--quantize-bits", "8",
                "--quantize-kv", "int8");

        QuantizationRunOptions options =
                new QuantizationRunCapability().snapshot(commandLine.getParseResult());

        assertEquals("awq", options.strategy());
        assertEquals(8, options.bits());
        assertEquals("int8", options.kvCacheMode());
    }

    @Test
    void snapshotsDefaults() {
        CommandLine commandLine = commandLine();
        commandLine.parseArgs();

        QuantizationRunOptions options =
                new QuantizationRunCapability().snapshot(commandLine.getParseResult());

        assertNull(options.strategy());
        assertEquals(4, options.bits());
        assertEquals("none", options.kvCacheMode());
    }

<<<<<<< HEAD
    @Test
    void rendersEffectiveInferenceAndKvCacheSettings() {
        String output = render(new QuantizationRunOptions("Turbo", 8, "turbo"), false);

        assertTrue(output.contains("Quantization: turbo -> bnb (8-bit)"));
        assertTrue(output.contains("KV cache quantization: turbo -> int4"));
    }

    @Test
    void suppressesQuantizationDetailsWhenBannerIsHiddenOrStrategyIsMissing() {
        assertEquals("", render(new QuantizationRunOptions("awq", 4, "none"), true));
        assertEquals("", render(new QuantizationRunOptions(null, 4, "none"), false));
    }

    @Test
    void rendersQuantizationCacheMetadataAndHonorsStructuredOutputSuppression() {
        Map<String, Object> metadata = Map.of(
                "quant_cache_state", "ready",
                "quant_cache_path", "/models/cache",
                "kv_cache_quantization", "int8");

        assertEquals(
                List.of("Quant cache: ready (/models/cache)", "--------------------------------------------------"),
                QuantizationCliRenderer.renderQuantCacheInfo(metadata, false));
        assertEquals(
                List.of("Effective KV cache quantization: int8", "--------------------------------------------------"),
                QuantizationCliRenderer.renderKvCacheQuantizationInfo(metadata));
        assertEquals(List.of(), QuantizationCliRenderer.renderQuantCacheInfo(metadata, true));
    }

    @Test
    void omitsQuantizationCacheLinesWhenMetadataHasNoState() {
        assertEquals(List.of(), QuantizationCliRenderer.renderQuantCacheInfo(Map.of(), false));
        assertEquals(List.of(), QuantizationCliRenderer.renderKvCacheQuantizationInfo(Map.of()));
    }

=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    private static CommandLine commandLine() {
        CommandLine commandLine = new CommandLine(new TestCommand());
        new QuantizationRunCapability().registerOptions(commandLine.getCommandSpec());
        return commandLine;
    }

<<<<<<< HEAD
    private static String render(QuantizationRunOptions options, boolean suppressBannerDetails) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        try (PrintStream capturedOut = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOut);
            QuantizationCliRenderer.print(options, suppressBannerDetails);
        } finally {
            System.setOut(originalOut);
        }
        return output.toString(StandardCharsets.UTF_8);
    }

=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    @Command
    private static final class TestCommand {
    }
}
