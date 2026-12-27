package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

import tech.kayys.aqli.cli.commands.engine.EngineSelectionRunOptions;

class GgufStandaloneRunArgumentsTest {

    @Test
    void buildsStandaloneArgsWithResolvedEngineBackendAndModelPrecedence() {
        var engineOptions = new EngineSelectionRunOptions(
                null, "cpu", true, false, false, false, false, null);
        var request = new GgufStandaloneRunArguments.Request(
                true,
                false,
                true,
                true,
                false,
                "/models/model.gguf",
                "/models/ignored.gguf",
                "ignored-model",
                "hello",
                64,
                0.4,
                20,
                0.8,
                engineOptions,
                false,
                null,
                null);

        assertArrayEquals(new String[] {
                "run",
                "--no-banner",
                "--no-info",
                "--raw",
                "--modelFile", "/models/model.gguf",
                "--prompt", "hello",
                "--max-tokens", "64",
                "--temperature", "0.4",
                "--top-k", "20",
                "--top-p", "0.8",
                "--engine", "java",
                "--backend", "cpu",
                "--provider", "gguf"
        }, GgufStandaloneRunArguments.build(request));
    }
}
