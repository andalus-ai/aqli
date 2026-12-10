package tech.kayys.aqli.cli.commands;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import tech.kayys.aqli.sdk.route.RunnerRoutePolicy;
import tech.kayys.aqli.sdk.route.RunnerRouteReport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RunRouteValidationCoordinatorTest {

    @TempDir
    Path tempDir;

    @Test
    void acceptsSupportedRoute() {
        RunRouteValidationCoordinator.ExecutionRouteValidation result =
                RunRouteValidationCoordinator.validatePreparedExecutionRoute(
                        "cpu", "example-model", null, false, false);

        assertTrue(result.allowed());
        assertEquals(0, result.exitCode());
        assertTrue(result.messages().isEmpty());
    }

    @Test
    void preservesLiteRtPreflightDiagnosticAndExitStatus() throws Exception {
        Path artifact = Files.createFile(tempDir.resolve("gemma-4-export.task"));
        String taskRunnerProperty = "aqli.litert.enable_experimental_gemma4_task_runner";
        String rawLiteRtLmProperty = "aqli.litert.enable_experimental_raw_litertlm";
        String previousTaskRunner = System.getProperty(taskRunnerProperty);
        String previousRawLiteRtLm = System.getProperty(rawLiteRtLmProperty);
        try {
            System.clearProperty(taskRunnerProperty);
            System.clearProperty(rawLiteRtLmProperty);

            RunRouteValidationCoordinator.ExecutionRouteValidation result =
                    RunRouteValidationCoordinator.validatePreparedExecutionRoute(
                            "litert", "gemma-4", artifact.toString(), false, false);

            assertFalse(result.allowed());
            assertEquals(0, result.exitCode());
            assertTrue(result.messages().get(0).contains("Gemma 4 LiteRT runner is disabled"));
        } finally {
            restoreProperty(taskRunnerProperty, previousTaskRunner);
            restoreProperty(rawLiteRtLmProperty, previousRawLiteRtLm);
        }
    }

    @Test
    void preparesDirectSafetensorRouteAndMetadataBeforeValidation() {
        RunnerRouteReport routeReport = RunnerRouteReport.from(
                null,
                null,
                false,
                null,
                RunnerRoutePolicy.select(null, null, null, false, false, false));

        RunRouteValidationCoordinator.PreparedExecutionRoute result =
                RunRouteValidationCoordinator.prepareExecutionRoute(
                        new RunRouteValidationCoordinator.ExecutionRouteOptions(
                                routeReport,
                                null,
                                "example-model",
                                null,
                                "cpu",
                                "safetensors",
                                true,
                                false,
                                false));

        assertEquals("safetensor", result.providerId());
        assertEquals("safetensor", result.executionProviderId());
        assertEquals("safetensor", result.metadata().get("effectiveProvider"));
        assertTrue(result.validation().allowed());
    }

    private static void restoreProperty(String key, String value) {
        if (value == null) {
            System.clearProperty(key);
        } else {
            System.setProperty(key, value);
        }
    }
}
