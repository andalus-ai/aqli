package tech.kayys.aqli.cli.commands.features.migration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Discovers the source jars and readable preferred-installation inventory for legacy pruning.
 * It performs no identity matching or filesystem mutation; those remain owned by the
 * per-artifact prune service and executor.
 */
public final class FeatureLegacyPruneDiscovery {
    private FeatureLegacyPruneDiscovery() {
    }

    public static <T> Result<T> discover(Request request, Operations<T> operations) throws IOException {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(operations, "operations");

        Path source = normalize(request.sourceRoot());
        Path target = normalize(request.targetRoot());
        if (source.equals(target)) {
            return result(source, target, Status.SAME_DIRECTORY, List.of(), List.of());
        }
        if (!Files.exists(source)) {
            return result(source, target, Status.SOURCE_MISSING, List.of(), List.of());
        }
        if (!Files.isDirectory(source)) {
            return result(source, target, Status.SOURCE_NOT_DIRECTORY, List.of(), List.of());
        }
        if (!Files.isDirectory(target)) {
            return result(source, target, Status.TARGET_MISSING, List.of(), List.of());
        }

        List<T> preferred = listJars(target, operations)
                .stream()
                .map(operations.inspector())
                .filter(operations.readable())
                .toList();
        List<Path> legacy = listJars(source, operations);
        return result(source, target, Status.READY, preferred, legacy);
    }

    private static <T> List<Path> listJars(Path root, Operations<T> operations) throws IOException {
        try (var stream = Files.list(root)) {
            return stream.filter(Files::isRegularFile)
                    .filter(operations.jarFile())
                    .map(FeatureLegacyPruneDiscovery::normalize)
                    .sorted()
                    .toList();
        }
    }

    private static <T> Result<T> result(
            Path source, Path target, Status status, List<T> preferred, List<Path> legacy) {
        return new Result<>(source, target, status, preferred, legacy);
    }

    private static Path normalize(Path path) {
        return Objects.requireNonNull(path, "path").toAbsolutePath().normalize();
    }

    public record Request(Path sourceRoot, Path targetRoot) {
        public Request {
            Objects.requireNonNull(sourceRoot, "sourceRoot");
            Objects.requireNonNull(targetRoot, "targetRoot");
        }
    }

    public record Operations<T>(
            Function<Path, T> inspector,
            Predicate<T> readable,
            Predicate<Path> jarFile) {
        public Operations {
            Objects.requireNonNull(inspector, "inspector");
            Objects.requireNonNull(readable, "readable");
            Objects.requireNonNull(jarFile, "jarFile");
        }
    }

    public record Result<T>(
            Path sourceRoot,
            Path targetRoot,
            Status status,
            List<T> preferredJars,
            List<Path> legacyJars) {
        public Result {
            preferredJars = List.copyOf(preferredJars);
            legacyJars = List.copyOf(legacyJars);
        }
    }

    public enum Status {
        READY,
        SAME_DIRECTORY,
        SOURCE_MISSING,
        SOURCE_NOT_DIRECTORY,
        TARGET_MISSING
    }
}
