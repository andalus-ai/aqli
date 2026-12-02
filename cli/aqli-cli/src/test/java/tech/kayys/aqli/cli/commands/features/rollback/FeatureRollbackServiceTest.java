package tech.kayys.aqli.cli.commands.features.rollback;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FeatureRollbackServiceTest {
    @TempDir
    Path tempDir;

    @Test
    void resolvesByMetadataWhenTheInstalledTargetCannotBeResolved() throws Exception {
        Path backup = Files.createFile(tempDir.resolve("previous.jar"));
        Path restoredTarget = tempDir.resolve("restored.jar");
        AtomicBoolean restored = new AtomicBoolean();

        FeatureRollbackService.Result<String, String> result = FeatureRollbackService.execute(
                new FeatureRollbackService.Request(tempDir, "extension-id", "latest", false, false),
                operations((root, target) -> { throw new IllegalArgumentException("not installed"); },
                        (root, filename, requested) -> { throw new IllegalArgumentException("no backup"); },
                        (root, target, requested) -> new FeatureRollbackService.Selection(restoredTarget, backup),
                        path -> "valid",
                        (root, targetPath, backupPath, dryRun) -> {
                            restored.set(true);
                            return "current-backup";
                        }));

        assertEquals(restoredTarget, result.targetPath());
        assertEquals(backup, result.backupPath());
        assertEquals("valid", result.backupReport());
        assertEquals("current-backup", result.currentBackup());
        assertTrue(restored.get());
    }

    @Test
    void doesNotRestoreWhenBackupInspectionFails() throws Exception {
        Path target = tempDir.resolve("target.jar");
        Path backup = Files.createFile(tempDir.resolve("backup.jar"));
        AtomicBoolean restored = new AtomicBoolean();

        assertThrows(IllegalArgumentException.class, () -> FeatureRollbackService.execute(
                new FeatureRollbackService.Request(tempDir, "target.jar", "latest", false, false),
                operations((root, requested) -> target,
                        (root, filename, requested) -> backup,
                        (root, requested, selected) -> null,
                        path -> "unreadable",
                        (root, targetPath, backupPath, dryRun) -> {
                            restored.set(true);
                            return null;
                        })));

        assertFalse(restored.get());
    }

    @Test
    void passesDryRunToRestoreOperation() throws Exception {
        Path target = tempDir.resolve("target.jar");
        Path backup = Files.createFile(tempDir.resolve("backup.jar"));
        AtomicBoolean dryRun = new AtomicBoolean();

        FeatureRollbackService.execute(
                new FeatureRollbackService.Request(tempDir, "target.jar", "latest", true, false),
                operations((root, requested) -> target,
                        (root, filename, requested) -> backup,
                        (root, requested, selected) -> null,
                        path -> "valid",
                        (root, targetPath, backupPath, preview) -> {
                            dryRun.set(preview);
                            return null;
                        }));

        assertTrue(dryRun.get());
    }

    @Test
    void rejectsMissingInstallDirectoryBeforeResolvingTargets() {
        Path missing = tempDir.resolve("missing");
        assertThrows(IllegalArgumentException.class, () -> FeatureRollbackService.execute(
                new FeatureRollbackService.Request(missing, "target.jar", "latest", false, false),
                operations((root, target) -> { throw new AssertionError("must not resolve"); },
                        (root, filename, requested) -> { throw new AssertionError("must not select"); },
                        (root, target, requested) -> null,
                        path -> "valid",
                        (root, targetPath, backupPath, dryRun) -> null)));
    }

    private static FeatureRollbackService.Operations<String, String> operations(
            TargetResolver targetResolver,
            BackupSelector backupSelector,
            MetadataSelector metadataSelector,
            Inspector inspector,
            Restorer restorer) {
        return new FeatureRollbackService.Operations<>() {
            @Override
            public Path resolveTarget(Path root, String target) throws IOException {
                return targetResolver.resolve(root, target);
            }

            @Override
            public Path selectBackup(Path root, String filename, String requested) throws IOException {
                return backupSelector.select(root, filename, requested);
            }

            @Override
            public FeatureRollbackService.Selection selectByMetadata(Path root, String target, String requested)
                    throws IOException {
                return metadataSelector.select(root, target, requested);
            }

            @Override
            public String inspect(Path backupPath) {
                return inspector.inspect(backupPath);
            }

            @Override
            public boolean isFilenameTarget(String target, Path targetPath) {
                return true;
            }

            @Override
            public boolean matchesTarget(Path root, String report, String target) {
                return true;
            }

            @Override
            public String inspectionError(String report) {
                return "unreadable".equals(report) ? report : null;
            }

            @Override
            public String restore(Path root, Path targetPath, Path backupPath, boolean dryRun) throws IOException {
                return restorer.restore(root, targetPath, backupPath, dryRun);
            }
        };
    }

    @FunctionalInterface
    private interface TargetResolver {
        Path resolve(Path root, String target) throws IOException;
    }

    @FunctionalInterface
    private interface BackupSelector {
        Path select(Path root, String filename, String requested) throws IOException;
    }

    @FunctionalInterface
    private interface MetadataSelector {
        FeatureRollbackService.Selection select(Path root, String target, String requested) throws IOException;
    }

    @FunctionalInterface
    private interface Inspector {
        String inspect(Path backupPath);
    }

    @FunctionalInterface
    private interface Restorer {
        String restore(Path root, Path targetPath, Path backupPath, boolean dryRun) throws IOException;
    }
}
