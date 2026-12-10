package tech.kayys.aqli.cli.commands.plugin;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PromptlessExtensionModelPolicyTest {

    @Test
    void recognizesWebWorldModelReferencesCaseInsensitively() {
        assertTrue(PromptlessExtensionModelPolicy.allowsPromptlessRun("hf:Acme/WEBWORLD-1", null));
    }

    @Test
    void recognizesLocalExtensionReadmeMarker(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("README.md"), "A WebWorld world model extension.");

        assertTrue(PromptlessExtensionModelPolicy.allowsPromptlessRun(null, tempDir.toString()));
    }

    @Test
    void rejectsUnmarkedPathsAndInvalidPathReferences(@TempDir Path tempDir) {
        assertFalse(PromptlessExtensionModelPolicy.allowsPromptlessRun("hf:Acme/model", tempDir.toString()));
        assertFalse(PromptlessExtensionModelPolicy.allowsPromptlessRun(null, String.valueOf((char) 0)));
    }
}
