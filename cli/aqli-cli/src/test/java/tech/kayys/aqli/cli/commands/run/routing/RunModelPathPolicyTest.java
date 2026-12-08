package tech.kayys.aqli.cli.commands.run.routing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RunModelPathPolicyTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void resolvesExistingLocalPathsWithoutChoosingFileOrDirectoryPolicy() throws Exception {
        Path file = Files.createFile(temporaryDirectory.resolve("model.gguf"));
        Path directory = Files.createDirectory(temporaryDirectory.resolve("model-dir"));

        assertEquals(file, RunModelPathPolicy.resolveExistingLocalPath(file.toString()));
        assertEquals(directory, RunModelPathPolicy.resolveExistingLocalPath(directory.toString()));
    }

    @Test
    void returnsNullForBlankMissingAndNonPathReferences() {
        assertNull(RunModelPathPolicy.resolveExistingLocalPath(null));
        assertNull(RunModelPathPolicy.resolveExistingLocalPath(" "));
        assertNull(RunModelPathPolicy.resolveExistingLocalPath(
                temporaryDirectory.resolve("missing.gguf").toString()));
        assertNull(RunModelPathPolicy.resolveExistingLocalPath("https://example.invalid/model"));
    }

    @Test
    void recognizesProvidersThatConsumeResolvedLocalPaths() {
        for (String provider : new String[] {"safetensor", "GGUF", " native ", "litert", "onnx", "libtorch"}) {
            assertTrue(RunModelPathPolicy.shouldUseLocalModelPath(provider, "/models/model"));
        }
        assertFalse(RunModelPathPolicy.shouldUseLocalModelPath("remote", "/models/model"));
        assertFalse(RunModelPathPolicy.shouldUseLocalModelPath("gguf", null));
        assertFalse(RunModelPathPolicy.shouldUseLocalModelPath(null, "/models/model"));
    }

    @Test
    void resolvesSafetensorsFilesAndDirectoriesToCheckpointDirectory() throws Exception {
        Path checkpoint = Files.createDirectory(temporaryDirectory.resolve("checkpoint"));
        Path weights = Files.createFile(checkpoint.resolve("weights.safetensors"));
        Files.createFile(checkpoint.resolve("config.json"));

        assertEquals(checkpoint, RunModelPathPolicy.resolveSafetensorCheckpointPath(checkpoint.toString()));
        assertEquals(checkpoint, RunModelPathPolicy.resolveSafetensorCheckpointPath(weights.toString()));
    }

    @Test
    void rejectsMissingPathsAndNonSafetensorsFiles() throws Exception {
        Path ordinaryFile = Files.createFile(temporaryDirectory.resolve("model.gguf"));

        assertNull(RunModelPathPolicy.resolveSafetensorCheckpointPath(null));
        assertNull(RunModelPathPolicy.resolveSafetensorCheckpointPath(" "));
        assertNull(RunModelPathPolicy.resolveSafetensorCheckpointPath(
                temporaryDirectory.resolve("missing.safetensors").toString()));
        assertNull(RunModelPathPolicy.resolveSafetensorCheckpointPath(ordinaryFile.toString()));
        assertNull(RunModelPathPolicy.resolveSafetensorCheckpointPath("https://example.invalid/model"));
    }

    @Test
    void recognizesGgufReferencesCaseInsensitively() {
        assertTrue(RunModelPathPolicy.looksLikeGgufPath("model.GGUF"));
        assertTrue(RunModelPathPolicy.looksLikeGgufPath(" /models/model.gguf "));
        assertFalse(RunModelPathPolicy.looksLikeGgufPath("model.safetensors"));
        assertFalse(RunModelPathPolicy.looksLikeGgufPath(null));
    }

    @Test
    void normalizesQuantizationAliases() {
        assertEquals("bnb", RunModelPathPolicy.effectiveQuantizationStrategy(" TURBO "));
        assertEquals("int4", RunModelPathPolicy.effectiveQuantizationStrategy("GPTQ"));
        assertEquals("int4", RunModelPathPolicy.effectiveQuantizationStrategy("autoround"));
        assertEquals("none", RunModelPathPolicy.effectiveQuantizationStrategy(" NONE "));
        assertEquals("", RunModelPathPolicy.effectiveQuantizationStrategy(null));

        assertEquals("off", RunModelPathPolicy.effectiveKvQuantization(null));
        assertEquals("off", RunModelPathPolicy.effectiveKvQuantization(" none "));
        assertEquals("int8", RunModelPathPolicy.effectiveKvQuantization("INT8"));
        assertEquals("int4", RunModelPathPolicy.effectiveKvQuantization("turbo"));
        assertEquals("int4", RunModelPathPolicy.effectiveKvQuantization("int4"));
        assertEquals("custom", RunModelPathPolicy.effectiveKvQuantization("CUSTOM"));
    }
}
