package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LiteRtStandaloneRunCoordinatorTest {

    @Test
    void acceptsOnlyExistingLiteRtLmFiles(@TempDir Path directory) throws Exception {
        Path model = Files.createFile(directory.resolve("model.litertlm"));
        Path other = Files.createFile(directory.resolve("model.tflite"));

        assertTrue(LiteRtStandaloneRunCoordinator.isLiteRtModelFile(model.toString()));
        assertFalse(LiteRtStandaloneRunCoordinator.isLiteRtModelFile(other.toString()));
        assertFalse(LiteRtStandaloneRunCoordinator.isLiteRtModelFile(directory.toString()));
        assertFalse(LiteRtStandaloneRunCoordinator.isLiteRtModelFile(" "));
    }

    @Test
    void rejectsRouteReportModeAndDisabledFastPath(@TempDir Path directory) throws Exception {
        Path model = Files.createFile(directory.resolve("model.litertlm"));

        assertFalse(LiteRtStandaloneRunCoordinator.shouldUse(
                true, true, "hello", "litert", model.toString(), true));
        assertFalse(LiteRtStandaloneRunCoordinator.shouldUse(
                false, false, "hello", "litert", model.toString(), true));
    }

    @Test
    void delegatesEligibleExecutionWithBuiltArguments(@TempDir Path directory) throws Exception {
        Path model = Files.createFile(directory.resolve("model.litertlm"));
        String[] expected = {"run", "--modelFile", model.toString()};
        AtomicReference<String[]> actualArgs = new AtomicReference<>();
        AtomicInteger successCalls = new AtomicInteger();
        AtomicInteger failureCalls = new AtomicInteger();

        boolean handled = LiteRtStandaloneRunCoordinator.execute(
                false,
                true,
                "hello",
                "litert",
                model.toString(),
                true,
                path -> expected,
                args -> {
                    actualArgs.set(args);
                    return 0;
                },
                successCalls::incrementAndGet,
                status -> failureCalls.incrementAndGet());

        assertTrue(handled);
        assertArrayEquals(expected, actualArgs.get());
        assertEquals(1, successCalls.get());
        assertEquals(0, failureCalls.get());
    }

    @Test
    void ineligibleExecutionDoesNotBuildArgumentsOrInvokeRunner(@TempDir Path directory) throws Exception {
        Path model = Files.createFile(directory.resolve("model.litertlm"));
        AtomicInteger argumentBuilds = new AtomicInteger();
        AtomicInteger runs = new AtomicInteger();

        boolean handled = LiteRtStandaloneRunCoordinator.execute(
                false,
                false,
                "hello",
                "litert",
                model.toString(),
                true,
                path -> {
                    argumentBuilds.incrementAndGet();
                    return new String[] {"run"};
                },
                args -> {
                    runs.incrementAndGet();
                    return 0;
                },
                () -> {},
                status -> {});

        assertFalse(handled);
        assertEquals(0, argumentBuilds.get());
        assertEquals(0, runs.get());
    }
}
