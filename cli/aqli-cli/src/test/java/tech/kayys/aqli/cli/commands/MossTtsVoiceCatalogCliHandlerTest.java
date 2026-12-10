package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;
import tech.kayys.aqli.cli.commands.audio.AudioRunCapability;
import tech.kayys.aqli.cli.commands.tts.TtsVoiceDiscoveryRunCapability;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

class MossTtsVoiceCatalogCliHandlerTest {
    private static final ObjectMapper JSON = new ObjectMapper();

    @TempDir
    Path tempDir;

    @Test
    void rendersFilteredVoiceCatalogAsJsonFromOptionSnapshots() throws Exception {
        Path modelDir = Files.createDirectory(tempDir.resolve("model"));
        Files.writeString(modelDir.resolve("browser_poc_manifest.json"), """
                {"builtin_voices":[
                  {"voice":"junhao","group":"English Female","display_name":"Junhao"},
                  {"voice":"kaito","group":"Japanese Male","display_name":"Kaito"}
                ]}
                """);
        Files.writeString(modelDir.resolve("tts_browser_onnx_meta.json"), "{}");

        CommandLine commandLine = new CommandLine(new TestCommand());
        AudioRunCapability audioCapability = new AudioRunCapability();
        TtsVoiceDiscoveryRunCapability voiceCapability = new TtsVoiceDiscoveryRunCapability();
        audioCapability.registerOptions(commandLine.getCommandSpec());
        voiceCapability.registerOptions(commandLine.getCommandSpec());
        CommandLine.ParseResult parseResult = commandLine.parseArgs(
                "--voice-lang", "en",
                "--voice-gender", "female",
                "--voices",
                "--voices-json",
                "--voice-search", "jun");

        MossTtsVoiceCatalogCliHandler handler = new MossTtsVoiceCatalogCliHandler(
                false,
                audioCapability.snapshot(parseResult),
                voiceCapability.snapshot(parseResult));
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOut = System.out;
        try (PrintStream capturedOut = new PrintStream(output, true, StandardCharsets.UTF_8)) {
            System.setOut(capturedOut);
            assertEquals(0, handler.printTtsVoices(null, modelDir.toString()));
        } finally {
            System.setOut(originalOut);
        }

        JsonNode payload = JSON.readTree(output.toString(StandardCharsets.UTF_8));
        assertEquals(1, payload.path("matched").asInt());
        assertEquals("en", payload.path("filter").path("language").asText());
        assertEquals("female", payload.path("filter").path("gender").asText());
        assertEquals("junhao", payload.path("voices").get(0).path("voice").asText());
    }

    @CommandLine.Command
    private static class TestCommand {
    }
}
