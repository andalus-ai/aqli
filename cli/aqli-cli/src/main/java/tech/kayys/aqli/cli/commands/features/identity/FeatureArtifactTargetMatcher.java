package tech.kayys.aqli.cli.commands.features.identity;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Matches a user-supplied extension target against an inspected artifact identity.
 *
 * <p>Archive inspection and manifest decoding belong to the caller. This class
 * owns only the matching rules shared by extension lifecycle commands.</p>
 */
public final class FeatureArtifactTargetMatcher {
    private FeatureArtifactTargetMatcher() {
    }

    public static boolean matches(Path root, String rawTarget, ArtifactIdentity artifact) {
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(artifact, "artifact");
        String target = rawTarget == null ? "" : rawTarget.trim();
        if (target.isEmpty()) {
            return false;
        }

        Path path = normalize(Path.of(artifact.path()));
        String filename = path.getFileName() == null ? "" : path.getFileName().toString();
        String stem = filename.endsWith(".jar") ? filename.substring(0, filename.length() - 4) : filename;
        if (target.equals(filename) || target.equals(stem) || target.equals(path.toString())) {
            return true;
        }
        try {
            Path targetPath = normalize(Path.of(target));
            if (targetPath.equals(path) && targetPath.startsWith(normalize(root))) {
                return true;
            }
        } catch (InvalidPathException ignored) {
            // Fall through to descriptor and provider identity matching.
        }

        if (target.equals(artifact.manifestId()) || target.equals(artifact.pluginDescriptorId())) {
            return true;
        }
        if (matchesClass(target, artifact.pluginMainClass())) {
            return true;
        }
        if (matchesAny(target, artifact.providers())
                || matchesAny(target, artifact.adapterProviders())
                || matchesAny(target, artifact.modelFamilyProviders())
                || matchesAny(target, artifact.aqliPluginProviders())) {
            return true;
        }
        for (String familyId : artifact.modelFamilyIds()) {
            if (target.equals(familyId) || target.equals("model-family/" + familyId)) {
                return true;
            }
        }
        return artifact.capabilityIds().contains(target);
    }

    private static boolean matchesAny(String target, List<String> classNames) {
        for (String className : classNames) {
            if (matchesClass(target, className)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesClass(String target, String className) {
        return target.equals(className) || target.equals(simpleClassName(className));
    }

    private static String simpleClassName(String className) {
        int dot = className == null ? -1 : className.lastIndexOf('.');
        return dot < 0 ? String.valueOf(className) : className.substring(dot + 1);
    }

    private static Path normalize(Path path) {
        return path.toAbsolutePath().normalize();
    }

    public record ArtifactIdentity(
            String path,
            String manifestId,
            String pluginDescriptorId,
            String pluginMainClass,
            List<String> providers,
            List<String> adapterProviders,
            List<String> modelFamilyProviders,
            List<String> aqliPluginProviders,
            List<String> modelFamilyIds,
            List<String> capabilityIds) {
        public ArtifactIdentity {
            Objects.requireNonNull(path, "path");
            providers = immutable(providers);
            adapterProviders = immutable(adapterProviders);
            modelFamilyProviders = immutable(modelFamilyProviders);
            aqliPluginProviders = immutable(aqliPluginProviders);
            modelFamilyIds = immutable(modelFamilyIds);
            capabilityIds = immutable(capabilityIds);
        }

        private static List<String> immutable(List<String> values) {
            return values == null ? List.of() : List.copyOf(values);
        }
    }
}
