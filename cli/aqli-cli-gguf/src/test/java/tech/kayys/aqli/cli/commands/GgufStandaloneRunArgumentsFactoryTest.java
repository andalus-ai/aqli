package tech.kayys.aqli.cli.commands;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class GgufStandaloneRunArgumentsFactoryTest {

    @Test
    void resolvesEngineAndBackendBeforeBuildingStandaloneArguments() {
        String[] args = GgufStandaloneRunArgumentsFactory.toArgs(new GgufStandaloneRunArgumentsFactory.Request(
                "/models/model.gguf", null, null, "hello",
                96, 0.65, 32, 0.92,
                true, true, true, "custom-engine",
                " metal ", true, "vulkan", null,
                false, true, false, true));

        assertArrayEquals(new String[] {
                "run", "--no-info", "--debug-prompt",
                "--modelFile", "/models/model.gguf",
                "--prompt", "hello",
                "--max-tokens", "96",
                "--temperature", "0.65",
                "--top-k", "32",
                "--top-p", "0.92",
                "--engine", "benchmark",
                "--backend", "metal",
                "--provider", "gguf"
        }, args);
    }

    @Test
    void appliesCpuDefaultAndPreservesExplicitEngineWhenBooleanFlagsAreAbsent() {
        String[] args = GgufStandaloneRunArgumentsFactory.toArgs(new GgufStandaloneRunArgumentsFactory.Request(
                null, "/models/checkpoint", "ignored-id", null,
                16, 0.1, 8, 0.8,
                false, false, false, "  java  ",
                null, true, "vulkan", "custom",
                true, false, true, false));

        assertArrayEquals(new String[] {
                "run", "--no-banner", "--raw",
                "--model-path", "/models/checkpoint",
                "--max-tokens", "16",
                "--temperature", "0.1",
                "--top-k", "8",
                "--top-p", "0.8",
                "--engine", "java",
                "--backend", "cpu",
                "--provider", "custom"
        }, args);
    }

    @Test
    void usesInheritedPlatformWhenCpuAndExplicitBackendAreAbsent() {
        String[] args = GgufStandaloneRunArgumentsFactory.toArgs(new GgufStandaloneRunArgumentsFactory.Request(
                null, null, "model-id", null,
                1, 0.0, 0, 1.0,
                false, false, false, null,
                " ", false, " metal ", null,
                false, false, false, false));

        assertArrayEquals(new String[] {
                "run", "--model", "model-id",
                "--max-tokens", "1",
                "--temperature", "0.0",
                "--top-k", "0",
                "--top-p", "1.0",
                "--backend", "metal",
                "--provider", "gguf"
        }, args);
    }
}
