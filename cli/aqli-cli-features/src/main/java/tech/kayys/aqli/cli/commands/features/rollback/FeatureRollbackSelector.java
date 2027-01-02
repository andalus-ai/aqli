package tech.kayys.aqli.cli.commands.features.rollback;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/** Resolves a requested rollback backup without performing filesystem mutations. */
public final class FeatureRollbackSelector {
    private FeatureRollbackSelector() {}

    public static Path selectByFilename(
            String filename,
            String requested,
            List<Path> newestFirst,
            Predicate<Path> validExplicitPath) {
        Objects.requireNonNull(filename, "filename");
        Objects.requireNonNull(newestFirst, "newestFirst");
        Objects.requireNonNull(validExplicitPath, "validExplicitPath");
        if (newestFirst.isEmpty()) {
            throw new IllegalArgumentException("No rollback backups found for: " + filename);
        }

        String value = requested == null ? "" : requested.trim();
        if (value.isBlank() || "latest".equalsIgnoreCase(value)) {
            return newestFirst.getFirst();
        }
        for (Path backup : newestFirst) {
            if (matchesBackupName(backup, value)) {
                return backup;
            }
        }
        try {
            Path explicit = Path.of(value).toAbsolutePath().normalize();
            if (validExplicitPath.test(explicit)) {
                return explicit;
            }
        } catch (InvalidPathException ignored) {
            // Preserve the domain-specific no-match error below.
        }
        throw new IllegalArgumentException("No rollback backup matched: " + value);
    }

    public static Optional<Selection> selectByMetadata(List<BackupCandidate> candidates, String requested) {
        Objects.requireNonNull(candidates, "candidates");
        String value = requested == null ? "" : requested.trim();
        return candidates.stream()
                .filter(candidate -> value.isBlank() || "latest".equalsIgnoreCase(value)
                        || matchesBackupName(candidate.backupPath(), value))
                .sorted(Comparator.comparing(
                        candidate -> candidate.backupPath().getFileName() == null
                                ? "" : candidate.backupPath().getFileName().toString(),
                        Comparator.reverseOrder()))
                .findFirst()
                .map(candidate -> new Selection(candidate.targetPath(), candidate.backupPath()));
    }

    private static boolean matchesBackupName(Path backup, String requested) {
        String backupName = backup.getFileName() == null ? "" : backup.getFileName().toString();
        String stem = backupName.endsWith(".jar")
                ? backupName.substring(0, backupName.length() - 4) : backupName;
        if (requested.equals(backupName) || requested.equals(stem)) {
            return true;
        }
        try {
            return Path.of(requested).toAbsolutePath().normalize().equals(backup.toAbsolutePath().normalize());
        } catch (InvalidPathException ignored) {
            return false;
        }
    }

    public record BackupCandidate(Path targetPath, Path backupPath) {
        public BackupCandidate {
            Objects.requireNonNull(targetPath, "targetPath");
            Objects.requireNonNull(backupPath, "backupPath");
        }
    }

    public record Selection(Path targetPath, Path backupPath) {
        public Selection {
            Objects.requireNonNull(targetPath, "targetPath");
            Objects.requireNonNull(backupPath, "backupPath");
        }
    }
}
