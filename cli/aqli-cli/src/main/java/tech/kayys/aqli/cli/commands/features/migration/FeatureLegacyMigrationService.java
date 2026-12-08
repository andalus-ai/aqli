package tech.kayys.aqli.cli.commands.features.migration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Coordinates legacy-extension discovery and per-artifact migration execution.
 *
 * <p>Archive matching, backup creation, lock updates, and operation construction
 * remain in the caller because they depend on AQLI's extension inspection model.</p>
 */
public final class FeatureLegacyMigrationService {
    private FeatureLegacyMigrationService() {
    }

    public static <J, O> Result<J, O> execute(Request request, Operations<J, O> operations)
            throws IOException {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(operations, "operations");

        Path source = operations.normalize().apply(request.sourceRoot());
        Path target = operations.normalize().apply(request.targetRoot());
        if (source.equals(target)) {
            return result(State.SAME_DIRECTORY, source, target, List.of(), List.of());
        }
        if (!Files.exists(source)) {
            return result(State.SOURCE_MISSING, source, target, List.of(), List.of());
        }
        if (!Files.isDirectory(source)) {
            return result(State.SOURCE_NOT_DIRECTORY, source, target, List.of(), List.of());
        }
        if (!Files.isDirectory(target)) {
            return result(State.TARGET_MISSING, source, target, List.of(), List.of());
        }

        List<J> preferred = operations.inspectPreferred().apply(target).stream()
                .filter(Objects::nonNull)
                .filter(operations.readable())
                .toList();

        List<Path> legacyJars;
        try (var stream = Files.list(source)) {
            legacyJars = stream
                    .filter(Files::isRegularFile)
                    .filter(operations.jarFile())
                    .map(operations.normalize())
                    .sorted()
                    .toList();
        }

        List<O> outcomes = legacyJars.stream()
                .map(jar -> operations.migrate().apply(
                        jar,
                        new MigrationContext<>(source, target, request, preferred)))
                .toList();
        return result(State.READY, source, target, preferred, outcomes);
    }

    private static <J, O> Result<J, O> result(
            State state, Path source, Path target, List<J> preferred, List<O> outcomes) {
        return new Result<>(state, source, target, preferred, outcomes);
    }

    public record Request(
            Path sourceRoot,
            Path targetRoot,
            String target,
            boolean dryRun,
            String backupReason) {
        public Request {
            Objects.requireNonNull(sourceRoot, "sourceRoot");
            Objects.requireNonNull(targetRoot, "targetRoot");
        }
    }

    public record MigrationContext<J>(
            Path sourceRoot,
            Path targetRoot,
            Request request,
            List<J> preferredJars) {
        public MigrationContext {
            preferredJars = preferredJars == null ? List.of() : List.copyOf(preferredJars);
        }
    }

    public record Operations<J, O>(
            Function<Path, Path> normalize,
            Predicate<Path> jarFile,
            Function<Path, List<J>> inspectPreferred,
            Predicate<J> readable,
            BiFunction<Path, MigrationContext<J>, O> migrate) {
        public Operations {
            Objects.requireNonNull(normalize, "normalize");
            Objects.requireNonNull(jarFile, "jarFile");
            Objects.requireNonNull(inspectPreferred, "inspectPreferred");
            Objects.requireNonNull(readable, "readable");
            Objects.requireNonNull(migrate, "migrate");
        }
    }

    public record Result<J, O>(
            State state,
            Path sourceRoot,
            Path targetRoot,
            List<J> preferredJars,
            List<O> operations) {
        public Result {
            Objects.requireNonNull(state, "state");
            preferredJars = preferredJars == null ? List.of() : List.copyOf(preferredJars);
            operations = operations == null ? List.of() : List.copyOf(operations);
        }
    }

    public enum State {
        READY,
        SAME_DIRECTORY,
        SOURCE_MISSING,
        SOURCE_NOT_DIRECTORY,
        TARGET_MISSING
    }
}
