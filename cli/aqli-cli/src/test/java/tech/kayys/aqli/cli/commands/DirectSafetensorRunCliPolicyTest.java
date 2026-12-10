package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DirectSafetensorRunCliPolicyTest {

    @TempDir
    Path tempDir;

    @Test
    void explicitDirectFlagDoesNotRequireModelPath() {
        assertTrue(DirectSafetensorRunCliPolicy.effectiveDirect(true, false, null));
        assertFalse(DirectSafetensorRunCliPolicy.effectiveDirect(false, false, null));
    }

    @Test
    void explicitJavaUsesDirectRouteOnlyForSafetensorCheckpoints() throws Exception {
        Path checkpoint = Files.createDirectory(tempDir.resolve("checkpoint"));
        Files.writeString(checkpoint.resolve("config.json"), "{}");
        Files.createFile(checkpoint.resolve("model.safetensors"));

        assertTrue(DirectSafetensorRunCliPolicy.effectiveDirect(false, true, checkpoint.toString()));
        assertFalse(DirectSafetensorRunCliPolicy.effectiveDirect(false, true, tempDir.toString()));
    }

    @Test
    void explainsUnsupportedDirectRunOptionsInCliTerms() {
        assertEquals(
                "the DirectInferenceEngine bean is not available in this runtime",
                DirectSafetensorRunCliPolicy.declineReason(null, "prompt", null, null, false));
        assertEquals(
                "the direct engine currently needs --prompt",
                DirectSafetensorRunCliPolicy.declineReason(null, " ", null, null, true));
        assertEquals(
                "--session is not supported by the direct engine",
                DirectSafetensorRunCliPolicy.declineReason(null, "prompt", "session", null, true));
        assertEquals(
                "--grammar is not supported by the direct engine",
                DirectSafetensorRunCliPolicy.declineReason(null, "prompt", null, "grammar", true));
    }
}
