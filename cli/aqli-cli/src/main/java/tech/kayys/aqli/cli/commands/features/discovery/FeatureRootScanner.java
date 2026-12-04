package tech.kayys.aqli.cli.commands.features.discovery;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Performs filesystem-only discovery of candidate extension JARs under configured roots.
 *
 * <p>Archive inspection, install-lock interpretation, and missing-lock reconciliation
 * remain with the caller. The supplied predicates keep archive naming and path
 * normalization policy in their existing owners.</p>
 */
public final class FeatureRootScanner {
    private FeatureRootScanner() {
    }

    public static List<RootScan> scan(
            List<Path> roots,
            Predicate<Path> isJar,
            UnaryOperator<Path> normalize) {
        if (roots == null || roots.isEmpty()) {
            return List.of();
        }
        List<RootScan> scans = new ArrayList<>();
        for (Path root : roots) {
            boolean exists = Files.exists(root);
            boolean directory = Files.isDirectory(root);
            boolean regularFile = Files.isRegularFile(root);
            List<Path> jars = new ArrayList<>();
            String error = "";
            if (regularFile && isJar.test(root)) {
                jars.add(normalize.apply(root));
            } else if (directory) {
                try (var stream = Files.list(root)) {
                    stream.filter(Files::isRegularFile)
                            .filter(isJar)
                            .map(normalize)
                            .sorted(Comparator.naturalOrder())
                            .forEach(jars::add);
                } catch (IOException | SecurityException exception) {
                    error = exception.getMessage() == null
                            ? exception.getClass().getSimpleName()
                            : exception.getMessage();
                }
            }
            scans.add(new RootScan(root.toString(), exists, directory, regularFile, jars, error));
        }
        return List.copyOf(scans);
    }

    public record RootScan(
            String path,
            boolean exists,
            boolean directory,
            boolean regularFile,
            List<Path> jarPaths,
            String error) {
        public RootScan {
            path = path == null ? "" : path;
            jarPaths = jarPaths == null ? List.of() : List.copyOf(jarPaths);
            error = error == null ? "" : error;
        }
    }
}
