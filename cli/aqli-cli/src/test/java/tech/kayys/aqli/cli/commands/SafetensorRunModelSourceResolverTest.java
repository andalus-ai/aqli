package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SafetensorRunModelSourceResolverTest {

    @TempDir
    Path tempDir;

    @Test
    void identifiesOnlyValidSafetensorCheckpointPaths() throws Exception {
        Path checkpoint = checkpointDirectory();
        Path weights = checkpoint.resolve("model.safetensors");
        Path singularWeights = checkpoint.resolve("model.safetensor");
        Files.createFile(singularWeights);

        assertTrue(SafetensorRunModelSourceResolver.isSafetensorModelPath(checkpoint.toString()));
        assertTrue(SafetensorRunModelSourceResolver.isSafetensorModelPath(weights.toString()));
        assertTrue(SafetensorRunModelSourceResolver.isSafetensorModelPath(singularWeights.toString()));
        assertFalse(SafetensorRunModelSourceResolver.isSafetensorModelPath(tempDir.toString()));
    }

    @Test
    void resolvesLocalConversionSourceUsingCliModelReferencePrecedence() throws Exception {
        Path preferred = checkpointDirectory();
        Path later = checkpointDirectory();
        Path singularWeights = Files.createFile(preferred.resolve("single.safetensor"));

        assertEquals(preferred.toAbsolutePath().normalize(),
                SafetensorRunModelSourceResolver.localCheckpointForConversion(
                        preferred.toString(), later.toString(), null, null, value -> false));
        assertEquals(later.toAbsolutePath().normalize(),
                SafetensorRunModelSourceResolver.localCheckpointForConversion(
                        null, later.toString(), null, null, value -> false));
        assertEquals(preferred.toAbsolutePath().normalize(),
                SafetensorRunModelSourceResolver.localCheckpointForConversion(
                        null, singularWeights.toString(), null, null, value -> false));
        assertNull(SafetensorRunModelSourceResolver.localCheckpointForConversion(
                null, null, null, "model.gguf", value -> value.endsWith(".gguf")));
    }

    @Test
    void recognizesExplicitSafetensorIntentWithoutMisclassifyingGgufReferences() throws Exception {
        Path checkpoint = checkpointDirectory();

        assertTrue(SafetensorRunModelSourceResolver.requestsSafetensorModel(
                "safetensors", null, null, null, null, value -> false));
        assertTrue(SafetensorRunModelSourceResolver.requestsSafetensorModel(
                null, null, checkpoint.resolve("model.safetensors").toString(), null, null, value -> false));
        assertTrue(SafetensorRunModelSourceResolver.requestsSafetensorModel(
                null, null, checkpoint.resolve("model.safetensor").toString(), null, null, value -> false));
        assertFalse(SafetensorRunModelSourceResolver.requestsSafetensorModel(
                null, null, null, null, "model.gguf", value -> value.endsWith(".gguf")));
    }

    private Path checkpointDirectory() throws Exception {
        Path checkpoint = Files.createDirectory(tempDir.resolve("checkpoint-" + System.nanoTime()));
        Files.writeString(checkpoint.resolve("config.json"), "{}");
        Files.createFile(checkpoint.resolve("model.safetensors"));
        return checkpoint;
    }
}
