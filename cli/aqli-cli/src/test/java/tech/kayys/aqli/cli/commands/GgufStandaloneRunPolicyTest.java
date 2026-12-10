package tech.kayys.aqli.cli.commands;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GgufStandaloneRunPolicyTest {

    @Test
    void selectsGgufWhenModelOrExecutionIntentSignalsGguf() {
        assertTrue(shouldUse(false, "hello", null, false, false, false, false, false,
                false, false, false, false, true));
        assertTrue(shouldUse(false, "hello", "gguf", true, false, false, false, false,
                false, false, false, false, false));
        assertTrue(shouldUse(false, "hello", null, false, false, true, true, true,
                false, false, false, false, false));
        assertTrue(shouldUse(false, "hello", null, false, true, false, false, false,
                false, false, false, false, false));
        assertTrue(shouldUse(false, "hello", null, false, false, false, false, false,
                true, false, false, false, false));
    }

    @Test
    void declinesWhenRouteReportOrPromptIsNotEligible() {
        assertFalse(shouldUse(true, "hello", null, false, false, false, false, false,
                false, false, false, false, true));
        assertFalse(shouldUse(false, " ", null, false, false, false, false, false,
                false, false, false, false, true));
        assertFalse(shouldUse(false, null, null, false, false, false, false, false,
                false, false, false, false, true));
    }

    @Test
    void explicitNonGgufProviderWinsOverGgufModelSignals() {
        assertFalse(shouldUse(false, "hello", "onnx", false, true, false, false, false,
                true, true, true, true, true));
    }

    @Test
    void explicitEngineDoesNotStealSafetensorUnlessLlamaCppWasExplicit() {
        assertFalse(shouldUse(false, "hello", null, false, false, true, true, false,
                false, false, false, false, false));
        assertTrue(shouldUse(false, "hello", null, false, false, true, true, true,
                false, false, false, false, false));
    }

    private static boolean shouldUse(
            boolean routeReportJson,
            String prompt,
            String providerId,
            boolean ggufProvider,
            boolean ggufPlugin,
            boolean explicitGgufEngine,
            boolean safetensorModel,
            boolean explicitLlamaCppEngine,
            boolean forceGguf,
            boolean ggufFormat,
            boolean ggufModelFile,
            boolean ggufModelPath,
            boolean ggufModelId) {
        return GgufStandaloneRunPolicy.shouldUse(new GgufStandaloneRunPolicy.Request(
                routeReportJson, prompt, providerId, ggufProvider, ggufPlugin,
                explicitGgufEngine, safetensorModel, explicitLlamaCppEngine,
                forceGguf, ggufFormat, ggufModelFile, ggufModelPath, ggufModelId));
    }
}
