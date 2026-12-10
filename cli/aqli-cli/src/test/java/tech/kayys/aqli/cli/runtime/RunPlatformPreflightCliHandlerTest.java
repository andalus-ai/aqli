package tech.kayys.aqli.cli.runtime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import tech.kayys.aqli.plugin.kernel.KernelPlatform;

class RunPlatformPreflightCliHandlerTest {

    @Test
    void cpuPlatformIsAllowedAndVerboseOutputIsRendered() {
        ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
        ByteArrayOutputStream errBytes = new ByteArrayOutputStream();
        try (PrintStream out = new PrintStream(outBytes, true, StandardCharsets.UTF_8);
                PrintStream err = new PrintStream(errBytes, true, StandardCharsets.UTF_8)) {
            RunPlatformPreflightCliHandler.Result result =
                    RunPlatformPreflightCliHandler.prepare(
                            KernelPlatform.CPU, false, true, out, err);

            assertTrue(result.allowed());
            assertFalse(result.metalPlatform());
        }

        assertTrue(outBytes.toString(StandardCharsets.UTF_8).contains("Platform:"));
        assertTrue(errBytes.toString(StandardCharsets.UTF_8).isEmpty());
    }

    @Test
    void routeReportDoesNotApplyRuntimeFallbackRefusal() {
        ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
        ByteArrayOutputStream errBytes = new ByteArrayOutputStream();
        try (PrintStream out = new PrintStream(outBytes, true, StandardCharsets.UTF_8);
                PrintStream err = new PrintStream(errBytes, true, StandardCharsets.UTF_8)) {
            RunPlatformPreflightCliHandler.Result result =
                    RunPlatformPreflightCliHandler.prepare(
                            KernelPlatform.CPU, true, true, out, err);

            assertTrue(result.allowed());
            assertFalse(result.metalPlatform());
        }
    }
}
