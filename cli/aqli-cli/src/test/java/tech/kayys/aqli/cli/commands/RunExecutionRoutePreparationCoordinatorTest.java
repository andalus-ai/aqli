package tech.kayys.aqli.cli.commands;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RunExecutionRoutePreparationCoordinatorTest {

    @Test
    void preservesRouteWhenNoAlternateRuntimeIsAvailable() {
        RunExecutionRoutePreparationCoordinator.Result result =
                RunExecutionRoutePreparationCoordinator.prepare(
                        new RunExecutionRoutePreparationCoordinator.Options(
                                null, "cpu", "example-model", null, "safetensors",
                                false, false, null, false),
                        provider -> false,
                        runtime -> false);

        assertTrue(result.allowed());
        assertEquals("cpu", result.providerId());
        assertEquals("example-model", result.modelId());
        assertNull(result.localPath());
        assertEquals("safetensors", result.format());
        assertNull(result.routeReport());
        assertTrue(result.standardOutput().isEmpty());
        assertTrue(result.standardError().isEmpty());
    }

    @Test
    void reportsUnsupportedLibtorchArtifactAndStopsRoutePreparation() {
        RunExecutionRoutePreparationCoordinator.Result result =
                RunExecutionRoutePreparationCoordinator.prepare(
                        new RunExecutionRoutePreparationCoordinator.Options(
                                null, "libtorch", "example-model", "/models/unsupported", "safetensors",
                                false, false, null, false),
                        provider -> false,
                        runtime -> false);

        assertFalse(result.allowed());
        assertTrue(result.standardOutput().isEmpty());
        assertEquals(2, result.standardError().size());
        assertTrue(result.standardError().getFirst().contains("currently needs a runnable TorchScript-style artifact"));
    }
}
