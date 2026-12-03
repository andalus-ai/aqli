package tech.kayys.aqli.cli.commands.features.rollback;

import tech.kayys.aqli.cli.commands.features.backup.FeatureBackupStore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/** Discovers rollback artifacts and delegates requested-name policy to the selector. */
public final class FeatureRollbackBackupResolver {
    private FeatureRollbackBackupResolver() {
    }

    public static Path selectByFilename(Path root, String filename, String requested) throws IOException {
        Path normalizedRoot = normalize(Objects.requireNonNull(root, "root"));
        List<Path> candidates = FeatureBackupStore.filesFor(normalizedRoot, filename);
        return FeatureRollbackSelector.selectByFilename(
                filename,
                requested,
                candidates,
                candidate -> Files.isRegularFile(candidate)
                        && isJar(candidate)
                        && isInsideBackupRoots(normalizedRoot, candidate));
    }

    public static Optional<FeatureRollbackSelector.Selection> selectByMetadata(
            Path root,
            String requestedBackup,
            Predicate<Path> matchesTarget) throws IOException {
        Path normalizedRoot = normalize(Objects.requireNonNull(root, "root"));
        Objects.requireNonNull(matchesTarget, "matchesTarget");
        List<FeatureRollbackSelector.BackupCandidate> matches = new ArrayList<>();
        for (Path backup : FeatureBackupStore.allFiles(normalizedRoot)) {
            if (!isInsideBackupRoots(normalizedRoot, backup) || !matchesTarget.test(backup)) {
                continue;
            }
            Path parent = backup.getParent();
            String filename = parent == null || parent.getFileName() == null
                    ? "" : parent.getFileName().toString();
            if (filename.isBlank()) {
                continue;
            }
            Path targetPath = normalize(normalizedRoot.resolve(filename));
            ensureInside(normalizedRoot, targetPath);
            matches.add(new FeatureRollbackSelector.BackupCandidate(targetPath, backup));
        }
        return FeatureRollbackSelector.selectByMetadata(matches, requestedBackup);
    }

    private static boolean isInsideBackupRoots(Path root, Path backup) {
        Path normalizedBackup = normalize(backup);
        return FeatureBackupStore.roots(root).stream()
                .map(FeatureRollbackBackupResolver::normalize)
                .anyMatch(normalizedBackup::startsWith);
    }

    private static boolean isJar(Path path) {
        return path.getFileName() != null
                && path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar");
    }

    private static Path normalize(Path path) {
        return path.toAbsolutePath().normalize();
    }

    private static void ensureInside(Path root, Path candidate) {
        if (!normalize(candidate).startsWith(normalize(root))) {
            throw new IllegalArgumentException("Path escapes extension directory: " + candidate);
        }
    }
}
