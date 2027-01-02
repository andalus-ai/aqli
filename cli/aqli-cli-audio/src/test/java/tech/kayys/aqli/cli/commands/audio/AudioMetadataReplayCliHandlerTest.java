package tech.kayys.aqli.cli.commands.audio;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;
import picocli.CommandLine.Command;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AudioMetadataReplayCliHandlerTest {

    @TempDir
    Path tempDir;

    @Test
    void replayValuesFillDefaultsWithoutOverridingExplicitCliValues() throws Exception {
        Path sidecar = Files.writeString(
                tempDir.resolve("replay.json"),
                """
                        {"replay_args":[
                          "--model","hf:replay",
                          "--provider","replay-provider",
                          "--runner","gguf",
                          "--prompt","replay prompt",
                          "--voice","ReplayVoice",
                          "--audio-format","flac",
                          "--output","replay.wav"
                        ]}
                        """);
        AudioMetadataReplayCliHandler.RunInputs current = inputs(
                "hf:cli", null, null, null, "cli-provider", null, "cli prompt", "chosen.wav",
                audioOptions("--audio-format", "wav"));

        AudioMetadataReplayCliHandler.Result result =
                AudioMetadataReplayCliHandler.load(sidecar.toString(), current);

        assertTrue(result.successful());
        assertEquals("hf:cli", result.inputs().modelId());
        assertEquals("cli-provider", result.inputs().providerId());
        assertEquals("gguf", result.inputs().runner());
        assertEquals("cli prompt", result.inputs().prompt());
        assertEquals("chosen.wav", result.inputs().outputPath());
        assertEquals("ReplayVoice", result.inputs().audioOptions().voice());
        assertEquals("wav", result.inputs().audioOptions().format());
        assertEquals(sidecar.toAbsolutePath().normalize().toString(), result.sidecarPath());
    }

    @Test
    void replayClassifiesLocalModelPathAndDerivesOutputExtension() throws Exception {
        Path modelDir = Files.createDirectory(tempDir.resolve("model"));
        String escapedModelDir = modelDir.toString().replace("\\", "\\\\");
        Path sidecar = Files.writeString(
                tempDir.resolve("replay.json"),
                """
                        {"output_path":"speech","replay_args":[
                          "--model","%s",
                          "--audio-format","flac"
                        ]}
                        """.formatted(escapedModelDir));

        AudioMetadataReplayCliHandler.Result result =
                AudioMetadataReplayCliHandler.load(
                        sidecar.toString(),
                        inputs(null, null, null, null, null, null, null, null, audioOptions()));

        assertTrue(result.successful());
        assertNull(result.inputs().modelId());
        assertEquals(modelDir.toString(), result.inputs().modelDir());
        assertEquals("speech-replay.flac", result.inputs().outputPath());
        assertEquals("flac", result.inputs().audioOptions().format());
    }

    @Test
    void reportsMissingReplaySidecar() {
        String replayPath = tempDir.resolve("missing.json").toString();

        AudioMetadataReplayCliHandler.Result result =
                AudioMetadataReplayCliHandler.load(
                        replayPath,
                        inputs(null, null, null, null, null, null, null, null, audioOptions()));

        assertFalse(result.successful());
        assertEquals("Error: audio metadata replay file not found: " + replayPath, result.error());
    }

    private static AudioMetadataReplayCliHandler.RunInputs inputs(
            String modelId,
            String modelDir,
            String modelFile,
            String modelPath,
            String providerId,
            String runner,
            String prompt,
            String outputPath,
            AudioRunOptions audioOptions) {
        return new AudioMetadataReplayCliHandler.RunInputs(
                modelId, modelDir, modelFile, modelPath, providerId, runner, prompt, outputPath, audioOptions);
    }

    private static AudioRunOptions audioOptions(String... args) {
        CommandLine commandLine = new CommandLine(new TestCommand());
        new AudioRunCapability().registerOptions(commandLine.getCommandSpec());
        commandLine.parseArgs(args);
        return new AudioRunCapability().snapshot(commandLine.getParseResult());
    }

    @Command
    private static final class TestCommand {
    }
}
