package tech.kayys.aqli.cli.commands.features.rollback;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

/**
 * Coordinates the mutating portion of a feature rollback.
 *
 * <p>Backup creation and install-lock projection remain supplied by their owning
 * components. This class owns only the ordering of the current-state backup,
 * artifact replacement, and lockfile refresh. It deliberately does not select
 * backups, inspect jars, or render command output.</p>
 */
public final class FeatureRollbackExecutor {
    private FeatureRollbackExecutor() {
    }

    public static <T> Result<T> execute(
            Path root,
            Path targetPath,
            Path sourceBackup,
            boolean dryRun,
            BackupCreator<T> backupCreator,
            InstallLockUpdater installLockUpdater) throws IOException {
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(targetPath, "targetPath");
        Objects.requireNonNull(sourceBackup, "sourceBackup");
        Objects.requireNonNull(backupCreator, "backupCreator");
        Objects.requireNonNull(installLockUpdater, "installLockUpdater");

        T currentBackup = null;
        if (!dryRun) {
            Files.createDirectories(root);
            if (Files.exists(targetPath)) {
                currentBackup = backupCreator.create(root, targetPath);
            }
            Files.copy(sourceBackup, targetPath, StandardCopyOption.REPLACE_EXISTING);
            installLockUpdater.update(root, targetPath);
        }
        return new Result<>(currentBackup, !dryRun);
    }

    @FunctionalInterface
    public interface BackupCreator<T> {
        T create(Path root, Path installedArtifact) throws IOException;
    }

    @FunctionalInterface
    public interface InstallLockUpdater {
        void update(Path root, Path restoredArtifact) throws IOException;
    }

    public record Result<T>(T currentBackup, boolean restored) {
    }
}
