package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import tech.kayys.aqli.sdk.runtime.AqliRuntime;

class RunModelSourceResolutionCoordinatorTest {

    @Test
    void explicitLocalModelInputPrecedesRepositoryPreparation(@TempDir Path tempDir) throws Exception {
        Path model = Files.writeString(tempDir.resolve("model.gguf"), "model");
        AqliRuntime runtime = mock(AqliRuntime.class);

        RunModelSourceResolutionCoordinator.Result result =
                RunModelSourceResolutionCoordinator.resolve(
                        request("model-reference", model.toString(), false, true),
                        runtime,
                        reference -> {
                            throw new AssertionError("repository fallback must not run");
                        },
                        progress -> {
                            throw new AssertionError("progress callback must not run");
                        });

        assertFalse(result.stopped());
        assertTrue(result.customModelPathUsed());
        assertEquals(model.toAbsolutePath().toString(), result.localPath());
        assertEquals(model.toAbsolutePath().toString(), result.modelId());
        assertEquals("gguf", result.format());
        assertFalse(result.repositoryResolutionSkipped());
        assertTrue(result.standardOutput().isEmpty());
        verifyNoInteractions(runtime);
    }

    @Test
    void mcpProviderSkipsLocalAndRepositoryModelResolution(@TempDir Path tempDir) throws Exception {
        Path model = Files.writeString(tempDir.resolve("model.gguf"), "model");
        AqliRuntime runtime = mock(AqliRuntime.class);

        RunModelSourceResolutionCoordinator.Result result =
                RunModelSourceResolutionCoordinator.resolve(
                        request("model-reference", model.toString(), true, true),
                        runtime,
                        reference -> {
                            throw new AssertionError("repository fallback must not run");
                        },
                        progress -> {
                            throw new AssertionError("progress callback must not run");
                        });

        assertFalse(result.stopped());
        assertFalse(result.customModelPathUsed());
        assertNull(result.localPath());
        assertEquals("model-reference", result.modelId());
        verifyNoInteractions(runtime);
    }

    @Test
    void routeReportCanSkipRepositoryResolutionWithoutStopping() {
        AqliRuntime runtime = mock(AqliRuntime.class);

        RunModelSourceResolutionCoordinator.Result result =
                RunModelSourceResolutionCoordinator.resolve(
                        request("model-reference", null, false, false),
                        runtime,
                        reference -> {
                            throw new AssertionError("repository fallback must not run");
                        },
                        progress -> {
                            throw new AssertionError("progress callback must not run");
                        });

        assertFalse(result.stopped());
        assertTrue(result.repositoryResolutionSkipped());
        assertEquals("model-reference", result.modelId());
        verifyNoInteractions(runtime);
    }

    private static RunModelSourceResolutionCoordinator.Request request(
            String modelId,
            String modelFile,
            boolean mcpProvider,
            boolean repositoryResolutionAllowed) {
        return new RunModelSourceResolutionCoordinator.Request(
                modelId,
                new ExplicitModelInputResolver.Options(
                        modelFile, null, null, false, false, false, null, null),
                true,
                false,
                false,
                repositoryResolutionAllowed,
                mcpProvider,
                new RunModelPreparationResolver.Options(
                        modelId, modelId, null, null, null,
                        null, null, false, false, false, true, java.util.List.of()));
    }
}
