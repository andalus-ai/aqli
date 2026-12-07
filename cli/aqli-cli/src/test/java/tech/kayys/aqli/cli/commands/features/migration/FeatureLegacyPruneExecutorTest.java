package tech.kayys.aqli.cli.commands.features.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FeatureLegacyPruneExecutorTest {
    private static final Path ROOT = Path.of("legacy");
    private static final Path JAR = ROOT.resolve("extension.jar");

    @Test
    void createsBackupBeforeDeletingAndRemovingLockEntry() throws Exception {
        List<String> calls = new ArrayList<>();
        FeatureLegacyPruneExecutor.Result<String> result = FeatureLegacyPruneExecutor.execute(
                new FeatureLegacyPruneExecutor.Request(ROOT, JAR, false, "migration"),
                new FeatureLegacyPruneExecutor.Operations<>(
                        (root, jar, reason) -> {
                            calls.add("backup:" + reason);
                            return "backup-record";
                        },
                        jar -> calls.add("delete"),
                        (root, jar) -> calls.add("remove-lock")));

        assertEquals(List.of("backup:migration", "delete", "remove-lock"), calls);
        assertEquals("backup-record", result.backup());
        assertEquals(false, result.dryRun());
        assertEquals(true, result.archived());
    }

    @Test
    void dryRunDoesNotInvokeMutationCollaborators() throws Exception {
        List<String> calls = new ArrayList<>();
        FeatureLegacyPruneExecutor.Result<String> result = FeatureLegacyPruneExecutor.execute(
                new FeatureLegacyPruneExecutor.Request(ROOT, JAR, true, "migration"),
                new FeatureLegacyPruneExecutor.Operations<>(
                        (root, jar, reason) -> {
                            calls.add("backup");
                            return "backup-record";
                        },
                        jar -> calls.add("delete"),
                        (root, jar) -> calls.add("remove-lock")));

        assertEquals(List.of(), calls);
        assertNull(result.backup());
        assertEquals(true, result.dryRun());
        assertEquals(true, result.archived());
    }

    @Test
    void backupFailurePreventsDeletionAndLockMutation() {
        List<String> calls = new ArrayList<>();
        assertThrows(IOException.class, () -> FeatureLegacyPruneExecutor.execute(
                new FeatureLegacyPruneExecutor.Request(ROOT, JAR, false, "migration"),
                new FeatureLegacyPruneExecutor.Operations<>(
                        (root, jar, reason) -> {
                            calls.add("backup");
                            throw new IOException("backup failed");
                        },
                        jar -> calls.add("delete"),
                        (root, jar) -> calls.add("remove-lock"))));

        assertEquals(List.of("backup"), calls);
    }

    @Test
    void lockRemovalFailureOccursAfterArtifactDeletion() {
        List<String> calls = new ArrayList<>();
        assertThrows(IOException.class, () -> FeatureLegacyPruneExecutor.execute(
                new FeatureLegacyPruneExecutor.Request(ROOT, JAR, false, "migration"),
                new FeatureLegacyPruneExecutor.Operations<>(
                        (root, jar, reason) -> {
                            calls.add("backup");
                            return "backup-record";
                        },
                        jar -> calls.add("delete"),
                        (root, jar) -> {
                            calls.add("remove-lock");
                            throw new IOException("lock update failed");
                        })));

        assertEquals(List.of("backup", "delete", "remove-lock"), calls);
    }
}
