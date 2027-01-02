package tech.kayys.aqli.cli.commands.features.rollback;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Application workflow for restoring an installed extension or plugin artifact.
 *
 * <p>The command owns directory-option interpretation and presentation. This
 * service owns target/backup resolution and the sequence that validates the
 * selected backup before delegating the mutation to the rollback executor.</p>
 */
public final class FeatureRollbackService {
    private FeatureRollbackService() {
    }

    public static <J, B> Result<J, B> execute(Request request, Operations<J, B> operations)
            throws IOException {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(operations, "operations");
        Path root = Objects.requireNonNull(request.root(), "root");
        if (!Files.isDirectory(root)) {
            throw new IllegalArgumentException((request.pluginRollback() ? "Plugin" : "Extension")
                    + " directory does not exist: " + root);
        }

        Path targetPath;
        Path backupPath;
        try {
            targetPath = operations.resolveTarget(root, request.target());
            String filename = targetPath.getFileName() == null
                    ? targetPath.toString() : targetPath.getFileName().toString();
            try {
                backupPath = operations.selectBackup(root, filename, request.backup());
            } catch (IllegalArgumentException selectionFailure) {
                Selection fallback = operations.selectByMetadata(root, request.target(), request.backup());
                if (fallback == null) {
                    throw selectionFailure;
                }
                targetPath = fallback.targetPath();
                backupPath = fallback.backupPath();
            }
        } catch (IllegalArgumentException resolutionFailure) {
            Selection fallback = operations.selectByMetadata(root, request.target(), request.backup());
            if (fallback == null) {
                throw resolutionFailure;
            }
            targetPath = fallback.targetPath();
            backupPath = fallback.backupPath();
        }

        J backupReport = operations.inspect(backupPath);
        if (!operations.isFilenameTarget(request.target(), targetPath)
                && !operations.matchesTarget(root, backupReport, request.target())) {
            Selection fallback = operations.selectByMetadata(root, request.target(), request.backup());
            if (fallback == null) {
                throw new IllegalArgumentException(
                        "No rollback backup matched feature target: " + request.target());
            }
            targetPath = fallback.targetPath();
            backupPath = fallback.backupPath();
            backupReport = operations.inspect(backupPath);
        }

        String inspectionError = operations.inspectionError(backupReport);
        if (inspectionError != null && !inspectionError.isBlank()) {
            throw new IllegalArgumentException("Backup extension jar is not readable: " + inspectionError);
        }

        B currentBackup = operations.restore(root, targetPath, backupPath, request.dryRun());
        return new Result<>(root, targetPath, backupPath, backupReport, currentBackup,
                request.pluginRollback(), request.dryRun());
    }

    public record Request(
            Path root,
            String target,
            String backup,
            boolean dryRun,
            boolean pluginRollback) {
        public Request {
            Objects.requireNonNull(root, "root");
        }
    }

    public record Selection(Path targetPath, Path backupPath) {
        public Selection {
            Objects.requireNonNull(targetPath, "targetPath");
            Objects.requireNonNull(backupPath, "backupPath");
        }
    }

    public record Result<J, B>(
            Path root,
            Path targetPath,
            Path backupPath,
            J backupReport,
            B currentBackup,
            boolean pluginRollback,
            boolean dryRun) {
    }

    public interface Operations<J, B> {
        Path resolveTarget(Path root, String target) throws IOException;

        Path selectBackup(Path root, String filename, String requested) throws IOException;

        Selection selectByMetadata(Path root, String target, String requested) throws IOException;

        J inspect(Path backupPath);

        boolean isFilenameTarget(String target, Path targetPath);

        boolean matchesTarget(Path root, J report, String target);

        String inspectionError(J report);

        B restore(Path root, Path targetPath, Path backupPath, boolean dryRun) throws IOException;
    }
}
