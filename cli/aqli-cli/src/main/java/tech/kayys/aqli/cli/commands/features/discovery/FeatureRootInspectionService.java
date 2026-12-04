package tech.kayys.aqli.cli.commands.features.discovery;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Coordinates root discovery with the caller-owned inspection workflow.
 *
 * <p>This service owns only the scan sequence. The handler retains ownership of
 * archive inspection, install-lock interpretation, and report construction.</p>
 */
public final class FeatureRootInspectionService {
    private FeatureRootInspectionService() {
    }

    public static <T> Result<T> inspect(
            List<Path> roots,
            Predicate<Path> isJar,
            UnaryOperator<Path> normalize,
            Handler<T> handler) {
        if (handler == null) {
            throw new IllegalArgumentException("Inspection handler is required");
        }
        List<FeatureRootScanner.RootScan> scans = FeatureRootScanner.scan(roots, isJar, normalize);
        List<T> reports = new ArrayList<>();
        for (FeatureRootScanner.RootScan scan : scans) {
            if (!scan.error().isBlank()) {
                reports.add(handler.directoryError(Path.of(scan.path()), scan.error()));
            } else if (scan.regularFile() && !scan.jarPaths().isEmpty()) {
                reports.add(handler.inspectJar(scan.jarPaths().getFirst()));
            } else if (scan.directory()) {
                reports.addAll(handler.inspectDirectory(Path.of(scan.path()), scan.jarPaths()));
            }
        }
        return new Result<>(scans, reports);
    }

    public interface Handler<T> {
        T inspectJar(Path jarPath);

        List<T> inspectDirectory(Path root, List<Path> jarPaths);

        T directoryError(Path root, String error);
    }

    public record Result<T>(List<FeatureRootScanner.RootScan> roots, List<T> jars) {
        public Result {
            roots = roots == null ? List.of() : List.copyOf(roots);
            jars = jars == null ? List.of() : List.copyOf(jars);
        }
    }
}
