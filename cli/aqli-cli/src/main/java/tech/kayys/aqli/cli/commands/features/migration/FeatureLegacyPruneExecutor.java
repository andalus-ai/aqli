package tech.kayys.aqli.cli.commands.features.migration;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Executes the mutation sequence for a legacy artifact already selected for pruning.
 *
 * <p>Decision-making and artifact inspection remain outside this executor. Storage and
 * install-lock operations are supplied by their owning boundaries.</p>
 */
public final class FeatureLegacyPruneExecutor {
    private FeatureLegacyPruneExecutor() {
    }

    public static <B> Result<B> execute(Request request, Operations<B> operations) throws IOException {
        if (request.dryRun()) {
            return new Result<>(true, true, null);
        }

        B backup = operations.createBackup().create(
                request.sourceRoot(), request.sourceJar(), request.backupReason());
        operations.artifactDeleter().delete(request.sourceJar());
        operations.installLockRemover().remove(request.sourceRoot(), request.sourceJar());
        return new Result<>(true, false, backup);
    }

    public record Request(Path sourceRoot, Path sourceJar, boolean dryRun, String backupReason) {
        public Request {
            if (sourceRoot == null) throw new IllegalArgumentException("sourceRoot is required");
            if (sourceJar == null) throw new IllegalArgumentException("sourceJar is required");
            backupReason = backupReason == null || backupReason.isBlank() ? "prune-legacy" : backupReason;
        }
    }

    public record Result<B>(boolean archived, boolean dryRun, B backup) {
    }

    public record Operations<B>(
            BackupCreator<B> createBackup,
            ArtifactDeleter artifactDeleter,
            InstallLockRemover installLockRemover) {
        public Operations {
            if (createBackup == null) throw new IllegalArgumentException("createBackup is required");
            if (artifactDeleter == null) throw new IllegalArgumentException("artifactDeleter is required");
            if (installLockRemover == null) throw new IllegalArgumentException("installLockRemover is required");
        }
    }

    @FunctionalInterface
    public interface BackupCreator<B> {
        B create(Path sourceRoot, Path sourceJar, String reason) throws IOException;
    }

    @FunctionalInterface
    public interface ArtifactDeleter {
        void delete(Path sourceJar) throws IOException;
    }

    @FunctionalInterface
    public interface InstallLockRemover {
        void remove(Path sourceRoot, Path sourceJar) throws IOException;
    }
}
