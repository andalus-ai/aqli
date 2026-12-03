package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LiteRtStandaloneRunPolicyTest {

    @Test
    void requiresEnabledSimplePromptAndLiteRtModelFile() {
        assertTrue(shouldUse(false, true, "hello", null, true, true));
        assertTrue(shouldUse(false, true, "hello", "litertlm", true, true));
        assertFalse(shouldUse(true, true, "hello", null, true, true));
        assertFalse(shouldUse(false, false, "hello", null, true, true));
        assertFalse(shouldUse(false, true, " ", null, true, true));
        assertFalse(shouldUse(false, true, "hello", "onnx", true, true));
        assertFalse(shouldUse(false, true, "hello", null, false, true));
        assertFalse(shouldUse(false, true, "hello", null, true, false));
    }

    private static boolean shouldUse(boolean report, boolean enabled, String prompt,
            String provider, boolean modelFile, boolean simpleText) {
        return LiteRtStandaloneRunPolicy.shouldUse(new LiteRtStandaloneRunPolicy.Request(
                report, enabled, prompt, provider, modelFile, simpleText));
    }
}
