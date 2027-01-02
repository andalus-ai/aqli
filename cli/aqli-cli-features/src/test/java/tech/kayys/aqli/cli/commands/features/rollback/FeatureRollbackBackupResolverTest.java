package tech.kayys.aqli.cli.commands.features.rollback;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import tech.kayys.aqli.cli.commands.features.backup.FeatureBackupStore;

class FeatureRollbackBackupResolverTest {
    @TempDir
    Path tempDir;

    @Test
    void selectsLatestBackupForTheRequestedArtifact() throws Exception {
        Path directory = Files.createDirectories(
                FeatureBackupStore.backupRoot(tempDir).resolve("extension.jar"));
        Path older = Files.createFile(directory.resolve("20260101--extension.jar"));
        Path newer = Files.createFile(directory.resolve("20260201--extension.jar"));

        assertEquals(newer, FeatureRollbackBackupResolver.selectByFilename(
                tempDir, "extension.jar", "latest"));
        assertTrue(Files.exists(older));
    }

    @Test
    void rejectsAnExplicitBackupOutsideManagedBackupRoots() throws Exception {
        Path directory = Files.createDirectories(
                FeatureBackupStore.backupRoot(tempDir).resolve("extension.jar"));
        Files.createFile(directory.resolve("20260201--extension.jar"));
        Path outside = Files.createFile(tempDir.resolve("outside.jar"));

        assertThrows(IllegalArgumentException.class,
                () -> FeatureRollbackBackupResolver.selectByFilename(
                        tempDir, "extension.jar", outside.toString()));
    }

    @Test
    void selectsMetadataMatchedBackupAndReturnsItsInstallTarget() throws Exception {
        Path directory = Files.createDirectories(
                FeatureBackupStore.backupRoot(tempDir).resolve("extension.jar"));
        Path backup = Files.createFile(directory.resolve("20260201--extension.jar"));

        Optional<FeatureRollbackSelector.Selection> selection =
                FeatureRollbackBackupResolver.selectByMetadata(
                        tempDir, "latest", candidate -> candidate.equals(backup));

        assertTrue(selection.isPresent());
        assertEquals(tempDir.resolve("extension.jar").toAbsolutePath().normalize(),
                selection.get().targetPath());
        assertEquals(backup.toAbsolutePath().normalize(), selection.get().backupPath());
    }

    @Test
    void returnsEmptyWhenNoBackupMatchesTheRequestedIdentity() throws Exception {
        Path directory = Files.createDirectories(
                FeatureBackupStore.backupRoot(tempDir).resolve("extension.jar"));
        Files.createFile(directory.resolve("20260201--extension.jar"));

        Optional<FeatureRollbackSelector.Selection> selection =
                FeatureRollbackBackupResolver.selectByMetadata(tempDir, "latest", candidate -> false);

        assertFalse(selection.isPresent());
    }
}
