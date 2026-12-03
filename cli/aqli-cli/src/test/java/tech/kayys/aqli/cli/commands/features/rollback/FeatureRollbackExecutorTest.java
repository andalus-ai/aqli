package tech.kayys.aqli.cli.commands.features.rollback;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class FeatureRollbackExecutorTest {
    @TempDir
    Path tempDir;

    @Test
    void backsUpCurrentArtifactBeforeReplacingAndRefreshingLock() throws Exception {
        Path root = Files.createDirectory(tempDir.resolve("extensions"));
        Path installed = Files.writeString(root.resolve("demo.jar"), "installed");
        Path backup = Files.writeString(tempDir.resolve("backup.jar"), "backup");
        List<String> events = new ArrayList<>();

        var result = FeatureRollbackExecutor.execute(
                root, installed, backup, false,
                (rollbackRoot, artifact) -> {
                    assertEquals(root, rollbackRoot);
                    assertEquals("installed", Files.readString(artifact));
                    events.add("backup");
                    return "saved-current";
                },
                (rollbackRoot, artifact) -> {
                    assertEquals(root, rollbackRoot);
                    assertEquals("backup", Files.readString(artifact));
                    events.add("lock");
                });

        assertEquals(List.of("backup", "lock"), events);
        assertEquals("backup", Files.readString(installed));
        assertEquals("saved-current", result.currentBackup());
        assertTrue(result.restored());
    }

    @Test
    void createsNoBackupWhenTargetDoesNotExist() throws Exception {
        Path root = Files.createDirectory(tempDir.resolve("extensions"));
        Path target = root.resolve("new.jar");
        Path backup = Files.writeString(tempDir.resolve("backup.jar"), "backup");
        AtomicBoolean backupCreated = new AtomicBoolean();

        var result = FeatureRollbackExecutor.execute(
                root, target, backup, false,
                (rollbackRoot, artifact) -> {
                    backupCreated.set(true);
                    return "unexpected";
                },
                (rollbackRoot, artifact) -> assertEquals("backup", Files.readString(artifact)));

        assertFalse(backupCreated.get());
        assertNull(result.currentBackup());
        assertTrue(result.restored());
        assertEquals("backup", Files.readString(target));
    }

    @Test
    void dryRunDoesNotMutateOrInvokeCollaborators() throws Exception {
        Path root = tempDir.resolve("not-created");
        Path target = root.resolve("demo.jar");
        Path backup = Files.writeString(tempDir.resolve("backup.jar"), "backup");
        AtomicBoolean invoked = new AtomicBoolean();

        var result = FeatureRollbackExecutor.execute(
                root, target, backup, true,
                (rollbackRoot, artifact) -> {
                    invoked.set(true);
                    return "unexpected";
                },
                (rollbackRoot, artifact) -> invoked.set(true));

        assertFalse(invoked.get());
        assertFalse(Files.exists(root));
        assertNull(result.currentBackup());
        assertFalse(result.restored());
    }

    @Test
    void propagatesInstallLockFailureAfterArtifactReplacement() throws Exception {
        Path root = Files.createDirectory(tempDir.resolve("extensions"));
        Path target = Files.writeString(root.resolve("demo.jar"), "installed");
        Path backup = Files.writeString(tempDir.resolve("backup.jar"), "backup");

        assertThrows(IOException.class, () -> FeatureRollbackExecutor.execute(
                root, target, backup, false,
                (rollbackRoot, artifact) -> "saved-current",
                (rollbackRoot, artifact) -> {
                    throw new IOException("lockfile unavailable");
                }));
        // Preserve the existing command's failure semantics: lockfile errors are
        // reported, while the already-copied artifact remains restored.
        assertEquals("backup", Files.readString(target));
    }
}
