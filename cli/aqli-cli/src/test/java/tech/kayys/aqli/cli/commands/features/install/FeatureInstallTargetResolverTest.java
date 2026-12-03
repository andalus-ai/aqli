package tech.kayys.aqli.cli.commands.features.install;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FeatureInstallTargetResolverTest {
    @TempDir
    Path tempDir;

    @Test
    void resolvesExplicitExtensionDirectoryAndNormalizesJarName() {
        var target = FeatureInstallTargetResolver.resolve(
                tempDir.resolve("extensions").toString(), null, "custom", false,
                tempDir.resolve("default-extensions"), tempDir.resolve("default-plugins"));

        assertEquals(tempDir.resolve("extensions").toAbsolutePath().normalize(), target.directory());
        assertEquals("custom.jar", target.filename());
        assertEquals(target.directory().resolve("custom.jar"), target.path());
        assertFalse(target.pluginInstall());
    }

    @Test
    void routesModelFamilyInstallToDefaultPluginDirectory() {
        var target = FeatureInstallTargetResolver.resolve(
                null, null, "family.jar", true,
                tempDir.resolve("extensions"), tempDir.resolve("plugins"));

        assertEquals(tempDir.resolve("plugins").toAbsolutePath().normalize(), target.directory());
        assertTrue(target.pluginInstall());
    }

    @Test
    void explicitPluginDirectoryOverridesModelFamilyDefault() {
        var target = FeatureInstallTargetResolver.resolve(
                null, tempDir.resolve("custom-plugins").toString(), "family.jar", false,
                tempDir.resolve("extensions"), tempDir.resolve("plugins"));

        assertEquals(tempDir.resolve("custom-plugins").toAbsolutePath().normalize(), target.directory());
        assertTrue(target.pluginInstall());
    }

    @Test
    void rejectsConflictingDirectories() {
        assertThrows(IllegalArgumentException.class, () -> FeatureInstallTargetResolver.resolve(
                tempDir.resolve("extensions").toString(), tempDir.resolve("plugins").toString(), "x.jar", false,
                tempDir.resolve("default-extensions"), tempDir.resolve("default-plugins")));
    }

    @Test
    void rejectsFilenameContainingPathSegments() {
        assertThrows(IllegalArgumentException.class, () -> FeatureInstallTargetResolver.resolve(
                null, null, "../escape.jar", false,
                tempDir.resolve("extensions"), tempDir.resolve("plugins")));
    }

    @Test
    void doesNotCreateDestinationDirectories() {
        Path destination = tempDir.resolve("not-created");
        FeatureInstallTargetResolver.resolve(
                destination.toString(), null, "extension.jar", false,
                tempDir.resolve("default-extensions"), tempDir.resolve("default-plugins"));
        assertFalse(java.nio.file.Files.exists(destination));
    }
}
