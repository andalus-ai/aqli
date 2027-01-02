package tech.kayys.aqli.cli.commands.features.rollback;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/** Resolves an extension/plugin target path from pre-matched installed artifacts. */
public final class FeatureRollbackTargetResolver {
    private FeatureRollbackTargetResolver() {
    }

    public static Path resolve(Path root, String rawTarget, List<Path> matchingInstalledArtifacts) {
        Path normalizedRoot = normalize(Objects.requireNonNull(root, "root"));
        Objects.requireNonNull(matchingInstalledArtifacts, "matchingInstalledArtifacts");
        String target = rawTarget == null ? "" : rawTarget.trim();
        if (target.isBlank()) {
            throw new IllegalArgumentException("Rollback target is required");
        }

        if (matchingInstalledArtifacts.size() > 1) {
            String candidates = matchingInstalledArtifacts.stream()
                    .map(Path::toString)
                    .reduce((left, right) -> left + ", " + right)
                    .orElse("");
            throw new IllegalArgumentException(
                    "Multiple extension jars matched; use an exact filename: " + candidates);
        }
        if (matchingInstalledArtifacts.size() == 1) {
            Path match = normalize(matchingInstalledArtifacts.getFirst());
            ensureInside(normalizedRoot, match);
            return match;
        }

        String filename = target;
        try {
            Path targetPath = Path.of(target);
            if (targetPath.isAbsolute()) {
                Path normalized = normalize(targetPath);
                ensureInside(normalizedRoot, normalized);
                filename = normalized.getFileName() == null ? "" : normalized.getFileName().toString();
            } else if (!targetPath.getFileName().toString().equals(target)) {
                throw new IllegalArgumentException(
                        "Rollback target must be an installed feature or jar filename: " + target);
            }
        } catch (InvalidPathException e) {
            throw new IllegalArgumentException("Rollback target is not a valid path or feature id: " + target);
        }
        if (filename.isBlank()) {
            throw new IllegalArgumentException("Rollback target does not include a jar filename: " + target);
        }
        if (!filename.endsWith(".jar")) {
            filename += ".jar";
        }
        Path resolved = normalize(normalizedRoot.resolve(filename));
        ensureInside(normalizedRoot, resolved);
        return resolved;
    }

    public static boolean isFilenameTarget(String rawTarget, Path targetPath) {
        String target = rawTarget == null ? "" : rawTarget.trim();
        if (target.isBlank()) {
            return false;
        }
        String filename = targetPath == null || targetPath.getFileName() == null
                ? "" : targetPath.getFileName().toString();
        String stem = filename.endsWith(".jar") ? filename.substring(0, filename.length() - 4) : filename;
        if (target.equals(filename) || target.equals(stem) || target.endsWith(".jar")) {
            return true;
        }
        try {
            Path path = Path.of(target);
            return path.isAbsolute() || !path.getFileName().toString().equals(target);
        } catch (InvalidPathException ignored) {
            return false;
        }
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
