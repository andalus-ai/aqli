package tech.kayys.aqli.cli.commands;

<<<<<<< HEAD
import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

import tech.kayys.aqli.cli.commands.engine.EngineSelectionRunOptions;
=======
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732

class GgufStandaloneRunArgumentsTest {

    @Test
<<<<<<< HEAD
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
=======
    void prefersModelFileAndIncludesResolvedExecutionOptions() {
        String[] args = GgufStandaloneRunArguments.toArgs(new GgufStandaloneRunArguments.Options(
                "/models/model.gguf", "/ignored", "ignored-id", "hello",
                128, 0.7, 40, 0.9, "java", "cpu", "gguf",
                true, true, true, true));

        assertArrayEquals(new String[] {
                "run", "--no-banner", "--no-info", "--raw", "--debug-prompt",
                "--modelFile", "/models/model.gguf",
                "--prompt", "hello",
                "--max-tokens", "128",
                "--temperature", "0.7",
                "--top-k", "40",
                "--top-p", "0.9",
                "--engine", "java",
                "--backend", "cpu",
                "--provider", "gguf"
        }, args);
    }

    @Test
    void fallsBackFromModelFileToModelPathThenModelId() {
        assertArrayEquals(new String[] {
                "run", "--model-path", "/models/checkpoint", "--max-tokens", "32",
                "--temperature", "0.2", "--top-k", "10", "--top-p", "0.8",
                "--provider", "gguf"
        }, GgufStandaloneRunArguments.toArgs(new GgufStandaloneRunArguments.Options(
                " ", "/models/checkpoint", "model-id", null,
                32, 0.2, 10, 0.8, null, null, null,
                false, false, false, false)));

        assertArrayEquals(new String[] {
                "run", "--model", "model-id", "--max-tokens", "32",
                "--temperature", "0.2", "--top-k", "10", "--top-p", "0.8",
                "--provider", "gguf"
        }, GgufStandaloneRunArguments.toArgs(new GgufStandaloneRunArguments.Options(
                null, null, "model-id", null,
                32, 0.2, 10, 0.8, null, null, null,
                false, false, false, false)));
    }

    @Test
    void omitsBlankOptionalArgumentsAndUsesExplicitProvider() {
        assertArrayEquals(new String[] {
                "run", "--max-tokens", "1", "--temperature", "0.0",
                "--top-k", "0", "--top-p", "1.0", "--provider", "custom"
        }, GgufStandaloneRunArguments.toArgs(new GgufStandaloneRunArguments.Options(
                null, null, null, " ", 1, 0.0, 0, 1.0,
                " ", null, "custom", false, false, false, false)));
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    }
}
