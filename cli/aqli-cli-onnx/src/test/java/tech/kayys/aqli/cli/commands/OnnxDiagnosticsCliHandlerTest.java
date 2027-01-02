package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;

import tech.kayys.aqli.cli.commands.diagnostics.OnnxDiagnosticsRunOptions;

class OnnxDiagnosticsCliHandlerTest {

    @Test
    void runsDiagnosticsBeforeProbeAndReturnsHighestExitCode() {
        List<String> calls = new ArrayList<>();
        OnnxDiagnosticsRunOptions options = new OnnxDiagnosticsRunOptions(true, true, true, null, null);

        OptionalInt result = OnnxDiagnosticsCliHandler.runRequestedOperations(
                options,
                () -> {
                    calls.add("diagnostics");
                    return 2;
                },
                includePipeline -> {
                    calls.add("pipeline:" + includePipeline);
                    return 1;
                });

        assertEquals(List.of("diagnostics", "pipeline:true"), calls);
        assertTrue(result.isPresent());
        assertEquals(2, result.getAsInt());
    }

    @Test
    void runsProbeAloneWithPipelineSetting() {
        List<Boolean> pipelineSettings = new ArrayList<>();
        OnnxDiagnosticsRunOptions options = new OnnxDiagnosticsRunOptions(false, false, true, null, null);

        OptionalInt result = OnnxDiagnosticsCliHandler.runRequestedOperations(
                options,
                () -> {
                    throw new AssertionError("diagnostics should not run");
                },
                includePipeline -> {
                    pipelineSettings.add(includePipeline);
                    return 1;
                });

        assertEquals(List.of(true), pipelineSettings);
        assertTrue(result.isPresent());
        assertEquals(1, result.getAsInt());
    }

    @Test
    void returnsEmptyWhenNoOnnxOperationWasRequested() {
        OnnxDiagnosticsRunOptions options = new OnnxDiagnosticsRunOptions(false, false, false, null, null);

        OptionalInt result = OnnxDiagnosticsCliHandler.runRequestedOperations(
                options,
                () -> {
                    throw new AssertionError("diagnostics should not run");
                },
                includePipeline -> {
                    throw new AssertionError("probe should not run");
                });

        assertFalse(result.isPresent());
    }
}
