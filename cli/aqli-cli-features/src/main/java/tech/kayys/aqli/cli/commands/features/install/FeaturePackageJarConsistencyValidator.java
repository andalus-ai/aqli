package tech.kayys.aqli.cli.commands.features.install;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import tech.kayys.aqli.cli.commands.features.packaging.ExtensionPackageReader;

/**
 * Checks that the selected JAR agrees with the package-level metadata that
 * describes it. This is a validation-only operation and never reads or mutates
 * files.
 */
public final class FeaturePackageJarConsistencyValidator {
    private FeaturePackageJarConsistencyValidator() {
    }

    public static List<String> validate(
            Map<String, Object> packageManifest,
            Map<String, Object> jarManifest,
            String jarManifestEntryName) {
        if (packageManifest == null || jarManifest == null) {
            return List.of();
        }

        List<String> warnings = new ArrayList<>();
        appendFieldWarning(packageManifest, jarManifest, "id", warnings);
        appendFieldWarning(packageManifest, jarManifest, "name", warnings);
        appendFieldWarning(packageManifest, jarManifest, "version", warnings);
        appendRequiresWarnings(packageManifest, jarManifest, warnings);

        Map<String, Object> artifact = ExtensionPackageReader.packageJarArtifact(packageManifest);
        String expectedManifest = value(artifact, "manifest");
        if (!expectedManifest.isBlank()
                && jarManifestEntryName != null
                && !expectedManifest.equals(jarManifestEntryName)) {
            warnings.add("Extension package artifact manifest differs from jar manifest entry: package "
                    + expectedManifest + ", jar " + jarManifestEntryName);
        }
        return List.copyOf(warnings);
    }

    private static void appendFieldWarning(
            Map<String, Object> packageManifest,
            Map<String, Object> jarManifest,
            String key,
            List<String> warnings) {
        String packageValue = value(packageManifest, key);
        if (packageValue.isBlank()) {
            return;
        }
        String jarValue = value(jarManifest, key);
        if (!packageValue.equals(jarValue)) {
            warnings.add("Extension package " + key + " differs from jar manifest " + key + ": package "
                    + packageValue + ", jar " + firstNonBlank(jarValue, "<blank>"));
        }
    }

    private static void appendRequiresWarnings(
            Map<String, Object> packageManifest,
            Map<String, Object> jarManifest,
            List<String> warnings) {
        Map<String, String> packageRequires = stringMap(packageManifest.get("requires"));
        if (packageRequires.isEmpty()) {
            return;
        }
        Map<String, String> jarRequires = stringMap(jarManifest.get("requires"));
        for (Map.Entry<String, String> entry : packageRequires.entrySet()) {
            String key = entry.getKey();
            String packageValue = entry.getValue();
            if (!jarRequires.containsKey(key)) {
                warnings.add("Extension package requires." + key + " is missing from jar manifest requires");
                continue;
            }
            String jarValue = jarRequires.get(key);
            if (!packageValue.equals(jarValue)) {
                warnings.add("Extension package requires." + key
                        + " differs from jar manifest requires." + key + ": package "
                        + packageValue + ", jar " + firstNonBlank(jarValue, "<blank>"));
            }
        }
    }

    private static Map<String, String> stringMap(Object value) {
        if (!(value instanceof Map<?, ?> rawMap)) {
            return Map.of();
        }
        Map<String, String> result = new LinkedHashMap<>();
        rawMap.forEach((key, item) -> {
            if (key != null) {
                result.put(String.valueOf(key).trim(), item == null ? "" : String.valueOf(item).trim());
            }
        });
        return Map.copyOf(result);
    }

    private static String value(Map<String, Object> values, String key) {
        Object raw = values == null ? null : values.get(key);
        return raw == null ? "" : String.valueOf(raw).trim();
    }

    private static String firstNonBlank(String... values) {
        for (String candidate : values) {
            if (candidate != null && !candidate.isBlank()) {
                return candidate.trim();
            }
        }
        return "";
    }
}
