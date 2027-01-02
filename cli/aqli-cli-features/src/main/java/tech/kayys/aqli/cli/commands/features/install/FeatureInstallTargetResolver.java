package tech.kayys.aqli.cli.commands.features.install;

import java.nio.file.Path;

/**
 * Resolves an extension installation destination without creating directories or
 * touching installed artifacts.
 */
public final class FeatureInstallTargetResolver {
    private FeatureInstallTargetResolver() {
    }

    public static boolean pluginInstallRequested(String pluginDir, String outputDir, boolean modelFamilyOnly) {
        return isConfigured(pluginDir) || (!isConfigured(outputDir) && modelFamilyOnly);
    }

    public static InstallTarget resolve(
            String outputDir,
            String pluginDir,
            String installedName,
            boolean modelFamilyOnly,
            Path defaultExtensionDirectory,
            Path defaultPluginDirectory) {
        if (isConfigured(pluginDir) && isConfigured(outputDir)) {
            throw new IllegalArgumentException(
                    "Use either --dir for extension installs or --plugin-dir for plugin installs, not both");
        }

        boolean pluginInstall = pluginInstallRequested(pluginDir, outputDir, modelFamilyOnly);
        Path directory = pluginInstall
                ? configuredOrDefault(pluginDir, defaultPluginDirectory)
                : configuredOrDefault(outputDir, defaultExtensionDirectory);
        String filename = normalizeFilename(installedName);
        Path target = normalize(directory.resolve(filename));
        if (!target.startsWith(normalize(directory))) {
            throw new IllegalArgumentException("Install target escapes its destination directory: " + target);
        }
        return new InstallTarget(normalize(directory), filename, target, pluginInstall);
    }

    private static Path configuredOrDefault(String configured, Path defaultDirectory) {
        return normalize(isConfigured(configured) ? Path.of(configured.trim()) : defaultDirectory);
    }

    private static String normalizeFilename(String installedName) {
        String filename = isConfigured(installedName) ? installedName.trim() : "";
        if (filename.isEmpty()) {
            throw new IllegalArgumentException("An installed artifact filename is required");
        }
        Path parsed = Path.of(filename);
        if (parsed.getFileName() == null || !parsed.getFileName().toString().equals(filename)) {
            throw new IllegalArgumentException("--as expects a filename, not a path: " + filename);
        }
        return filename.endsWith(".jar") ? filename : filename + ".jar";
    }

    private static boolean isConfigured(String value) {
        return value != null && !value.isBlank();
    }

    private static Path normalize(Path path) {
        return path.toAbsolutePath().normalize();
    }

    public record InstallTarget(Path directory, String filename, Path path, boolean pluginInstall) {
    }
}
