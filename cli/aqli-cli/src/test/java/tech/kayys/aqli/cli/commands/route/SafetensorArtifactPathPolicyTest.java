package tech.kayys.aqli.cli.commands.route;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SafetensorArtifactPathPolicyTest {

    @TempDir
    Path tempDir;

    @Test
    void identifiesSafetensorCheckpointDirectory() throws Exception {
        Path checkpoint = Files.createDirectory(tempDir.resolve("checkpoint"));
        Files.writeString(checkpoint.resolve("config.json"), "{}");
        Files.createFile(checkpoint.resolve("model.safetensors"));

        assertTrue(SafetensorArtifactPathPolicy.isSafetensorCheckpointDir(checkpoint.toString()));
        assertFalse(SafetensorArtifactPathPolicy.isSafetensorCheckpointDir(tempDir.toString()));
        assertFalse(SafetensorArtifactPathPolicy.isSafetensorCheckpointDir(null));
        assertFalse(SafetensorArtifactPathPolicy.isSafetensorCheckpointDir(" "));
    }

    @Test
    void identifiesIndividualSafetensorWeightFiles() throws Exception {
        Path weights = Files.createFile(tempDir.resolve("model.safetensors"));
        Path singularWeights = Files.createFile(tempDir.resolve("model.safetensor"));
        Path unrelated = Files.createFile(tempDir.resolve("model.bin"));
        Path directory = Files.createDirectory(tempDir.resolve("weights-dir"));

        assertTrue(SafetensorArtifactPathPolicy.isSafetensorWeightFile(weights.toString()));
        assertTrue(SafetensorArtifactPathPolicy.isSafetensorWeightFile(singularWeights.toString()));
        assertFalse(SafetensorArtifactPathPolicy.isSafetensorWeightFile(unrelated.toString()));
        assertFalse(SafetensorArtifactPathPolicy.isSafetensorWeightFile(directory.toString()));
        assertFalse(SafetensorArtifactPathPolicy.isSafetensorWeightFile(null));
        assertFalse(SafetensorArtifactPathPolicy.isSafetensorWeightFile(" "));
    }
}
