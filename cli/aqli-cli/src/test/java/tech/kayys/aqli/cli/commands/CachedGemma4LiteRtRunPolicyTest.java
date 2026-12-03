package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CachedGemma4LiteRtRunPolicyTest {

    @Test
    void requiresModelReferenceAndNoConflictingPath() {
        assertTrue(shouldUse(true, "gemma4", null, null, null, null, false, true));
        assertTrue(shouldUse(true, "gemma4", "", "", "", "litert", true, true));
        assertFalse(shouldUse(false, "gemma4", null, null, null, null, false, true));
        assertFalse(shouldUse(true, null, null, null, null, null, false, true));
        assertFalse(shouldUse(true, "gemma4", "model.safetensors", null, null, null, false, true));
        assertFalse(shouldUse(true, "gemma4", null, null, null, "onnx", false, true));
        assertFalse(shouldUse(true, "gemma4", null, null, null, "litert", false, false));
    }

    private static boolean shouldUse(boolean enabled, String modelId, String modelFile,
            String modelDir, String modelPath, String provider, boolean explicit, boolean simpleText) {
        return CachedGemma4LiteRtRunPolicy.shouldUse(new CachedGemma4LiteRtRunPolicy.Request(
                enabled, modelId, modelFile, modelDir, modelPath, provider, explicit, simpleText));
    }
}
