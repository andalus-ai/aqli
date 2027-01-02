package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SafetensorModelSourceResolverTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void recognizesOnlyCanonicalSafetensorsFormatNames() {
        assertTrue(SafetensorModelSourceResolver.requestsSafetensorModel(
                request("SafeTensor", null, null, null, null)));
        assertTrue(SafetensorModelSourceResolver.requestsSafetensorModel(
                request("safetensors", null, null, null, null)));
        assertFalse(SafetensorModelSourceResolver.requestsSafetensorModel(
                request("not-safetensor-compatible", null, null, null, null)));
        assertFalse(SafetensorModelSourceResolver.requestsSafetensorModel(null));
    }

    @Test
    void recognizesExplicitModelDirectoryAndSafetensorsFileHints() {
        assertTrue(SafetensorModelSourceResolver.requestsSafetensorModel(
                request(null, "/models/checkpoint", null, null, null)));
        assertTrue(SafetensorModelSourceResolver.requestsSafetensorModel(
                request(null, null, "/models/weights.safetensors", null, null)));
        assertFalse(SafetensorModelSourceResolver.requestsSafetensorModel(
                request(null, null, "/models/model.gguf", null, null)));
    }

    @Test
    void resolvesLocalCheckpointFromExplicitSourcesInPriorityOrder() throws Exception {
        Path first = checkpoint("first");
        Path second = checkpoint("second");

        Path resolved = SafetensorModelSourceResolver.localCheckpointForConversion(
                request(null, first.toString(), second.toString(), null, null));

        assertEquals(first, resolved);
    }

    @Test
    void resolvesCheckpointFromSafetensorsWeightFile() throws Exception {
        Path checkpoint = checkpoint("weights");
        Path weights = Files.createFile(checkpoint.resolve("weights.safetensors"));

        assertEquals(checkpoint, SafetensorModelSourceResolver.localCheckpointForConversion(
                request(null, null, weights.toString(), null, null)));
    }

    @Test
    void ignoresUnrelatedOrMissingLocalSources() throws Exception {
        Path gguf = Files.createFile(temporaryDirectory.resolve("model.gguf"));

        assertNull(SafetensorModelSourceResolver.localCheckpointForConversion(
                request(null, null, gguf.toString(), null, null)));
        assertNull(SafetensorModelSourceResolver.localCheckpointForConversion(
                request(null, null, null, "/missing/model", null)));
    }

    private Path checkpoint(String name) throws Exception {
        Path checkpoint = Files.createDirectory(temporaryDirectory.resolve(name));
        Files.createFile(checkpoint.resolve("config.json"));
        Files.createFile(checkpoint.resolve("model.safetensors"));
        return checkpoint;
    }

    private static SafetensorModelSourceResolver.Request request(
            String format,
            String modelDirectory,
            String modelFile,
            String modelPath,
            String modelId) {
        return new SafetensorModelSourceResolver.Request(
                format, modelDirectory, modelFile, modelPath, modelId);
    }
}
