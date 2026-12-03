package tech.kayys.aqli.cli.commands.features;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Matches a user-supplied extension/plugin target against inspected artifact identity.
 *
 * <p>Archive inspection remains with the extension inventory path. This class
 * owns only the stable identity and path matching rules shared by install,
 * remove, migration, backup and rollback commands.</p>
 */
public final class FeatureArtifactTargetMatcher {
    private FeatureArtifactTargetMatcher() {
    }

    public static boolean matchesTarget(Path root, Artifact artifact, String rawTarget) {
        if (root == null || artifact == null || artifact.path() == null) {
            return false;
        }
        String target = rawTarget == null ? "" : rawTarget.trim();
        if (target.isEmpty()) {
            return false;
        }

        Path path = artifact.path().toAbsolutePath().normalize();
        String filename = path.getFileName() == null ? "" : path.getFileName().toString();
        String stem = filename.endsWith(".jar") ? filename.substring(0, filename.length() - 4) : filename;
        if (target.equals(filename) || target.equals(stem) || target.equals(path.toString())) {
            return true;
        }
        try {
            Path targetPath = Path.of(target).toAbsolutePath().normalize();
            if (targetPath.equals(path) && targetPath.startsWith(root.toAbsolutePath().normalize())) {
                return true;
            }
        } catch (InvalidPathException ignored) {
            // Fall through to manifest/provider matching.
        }

        if (target.equals(artifact.extensionId()) || target.equals(artifact.pluginId())) {
            return true;
        }
        if (matchesClass(target, artifact.pluginMainClass())) {
            return true;
        }
        if (matchesAnyClass(target, artifact.providers())
                || matchesAnyClass(target, artifact.adapterProviders())
                || matchesAnyClass(target, artifact.modelFamilyProviders())
                || matchesAnyClass(target, artifact.aqliPluginProviders())) {
            return true;
        }
        for (String familyId : artifact.modelFamilyIds()) {
            if (target.equals(familyId) || target.equals("model-family/" + familyId)) {
                return true;
            }
        }
        return artifact.capabilityIds().contains(target);
    }

    private static boolean matchesAnyClass(String target, List<String> classNames) {
        return classNames.stream().anyMatch(value -> matchesClass(target, value));
    }

    private static boolean matchesClass(String target, String className) {
        if (className == null || className.isBlank()) {
            return false;
        }
        int dot = className.lastIndexOf('.');
        String simpleName = dot < 0 ? className : className.substring(dot + 1);
        return target.equals(className) || target.equals(simpleName);
    }

    public record Artifact(
            Path path,
            String extensionId,
            String pluginId,
            String pluginMainClass,
            List<String> providers,
            List<String> adapterProviders,
            List<String> modelFamilyProviders,
            List<String> aqliPluginProviders,
            List<String> modelFamilyIds,
            List<String> capabilityIds) {
        public Artifact {
            Objects.requireNonNull(path, "path");
            extensionId = text(extensionId);
            pluginId = text(pluginId);
            pluginMainClass = text(pluginMainClass);
            providers = copy(providers);
            adapterProviders = copy(adapterProviders);
            modelFamilyProviders = copy(modelFamilyProviders);
            aqliPluginProviders = copy(aqliPluginProviders);
            modelFamilyIds = copy(modelFamilyIds);
            capabilityIds = copy(capabilityIds);
        }

        private static List<String> copy(List<String> values) {
            return values == null ? List.of() : List.copyOf(values);
        }

        private static String text(String value) {
            return value == null ? "" : value.trim();
        }
    }
}
