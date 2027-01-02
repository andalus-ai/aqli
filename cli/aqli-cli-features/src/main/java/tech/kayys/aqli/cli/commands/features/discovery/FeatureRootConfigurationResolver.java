package tech.kayys.aqli.cli.commands.features.discovery;

import java.io.File;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/** Resolves configured and runtime extension roots without reading process state. */
public final class FeatureRootConfigurationResolver {
    private FeatureRootConfigurationResolver() {
    }

    public static List<Path> configuredRoots(List<String> configured, UnaryOperator<Path> normalize) {
        List<Path> roots = parse(configured);
        return normalizeDistinct(roots, normalize);
    }

    public static List<Path> runtimeRoots(
            List<String> extraRoots,
            String extensionPathProperty,
            String extensionPathEnvironment,
            String userHome,
            UnaryOperator<Path> normalize) {
        List<Path> roots = parse(extraRoots);
        add(roots, extensionPathProperty);
        add(roots, extensionPathEnvironment);
        if (userHome != null && !userHome.isBlank()) {
            roots.add(Path.of(userHome, ".aqli", "extensions"));
        }
        return normalizeDistinct(roots, normalize);
    }

    private static List<Path> parse(List<String> values) {
        List<Path> roots = new ArrayList<>();
        if (values != null) {
            values.forEach(value -> add(roots, value));
        }
        return roots;
    }

    private static void add(List<Path> roots, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        String separators = value.contains(File.pathSeparator)
                ? value
                : value.replace(',', File.pathSeparatorChar);
        for (String part : separators.split(Pattern.quote(File.pathSeparator))) {
            String candidate = part == null ? "" : part.trim();
            if (candidate.isEmpty()) {
                continue;
            }
            try {
                roots.add(Path.of(candidate));
            } catch (InvalidPathException ignored) {
                // Invalid configured entries are omitted, matching doctor behavior.
            }
        }
    }

    private static List<Path> normalizeDistinct(List<Path> roots, UnaryOperator<Path> normalize) {
        if (normalize == null) {
            throw new IllegalArgumentException("Path normalizer is required");
        }
        return roots.stream().map(normalize).distinct().toList();
    }
}
