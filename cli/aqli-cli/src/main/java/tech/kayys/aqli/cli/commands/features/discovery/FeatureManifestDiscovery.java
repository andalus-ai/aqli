package tech.kayys.aqli.cli.commands.features.discovery;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import tech.kayys.aqli.cli.commands.features.FeatureAdapterKinds;

/**
 * Converts manifest capability declarations into discovery records for scanned extensions.
 *
 * <p>The caller owns JAR inspection, manifest validation, and capability catalog
 * normalization. This component owns only the mapping from normalized manifest
 * metadata to discovered feature records.</p>
 */
public final class FeatureManifestDiscovery {
    private FeatureManifestDiscovery() {
    }

    public static List<DiscoveredFeature> discover(
            String jarPath,
            String validationStatus,
            Map<String, Object> manifest,
            List<Map<String, Object>> capabilities) {
        if (manifest == null || manifest.isEmpty() || capabilities == null || capabilities.isEmpty()) {
            return List.of();
        }
        String featureId = value(manifest, "id");
        String featureName = value(manifest, "name");
        String version = value(manifest, "version");
        String status = validationStatus == null || validationStatus.isBlank() ? "unknown" : validationStatus;
        List<DiscoveredFeature> rows = new ArrayList<>();
        for (Map<String, Object> capability : capabilities) {
            if (capability == null) {
                continue;
            }
            String kind = FeatureAdapterKinds.normalize(value(capability, "kind"));
            String id = value(capability, "id");
            if (id.isBlank()) {
                id = featureId;
            }
            if (id.isBlank()) {
                continue;
            }
            String name = firstNonBlank(value(capability, "name"), featureName, id);
            String family = firstNonBlank(value(capability, "family"), kind, "");
            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put("source", "scan");
            metadata.put("validation", status);
            metadata.put("feature_id", featureId);
            metadata.put("feature_name", featureName);
            metadata.put("feature_version", version);
            metadata.put("kind", kind);
            metadata.put("manifest_source", value(capability, "_manifest_source"));
            metadata.put("jar", jarPath == null ? "" : jarPath);
            putValue(metadata, capability, "provider");
            putValue(metadata, capability, "format");
            putValue(metadata, capability, "formats");
            putValue(metadata, capability, "targets");
            rows.add(new DiscoveredFeature(
                    id,
                    name,
                    version,
                    kind,
                    family,
                    stringList(capability.get("inputs")),
                    stringList(capability.get("outputs")),
                    stringList(capability.get("tags")),
                    Map.copyOf(metadata),
                    "scan-" + status,
                    value(capability, "class"),
                    jarPath == null ? "" : jarPath));
        }
        return List.copyOf(rows);
    }

    private static String value(Map<String, Object> values, String key) {
        Object raw = values == null ? null : values.get(key);
        return raw == null ? "" : String.valueOf(raw).trim();
    }

    private static String firstNonBlank(String first, String second, String third) {
        return first != null && !first.isBlank() ? first
                : second != null && !second.isBlank() ? second
                : third == null ? "" : third;
    }

    private static void putValue(Map<String, Object> target, Map<String, Object> source, String key) {
        Object raw = source.get(key);
        if (raw != null && !String.valueOf(raw).isBlank()) {
            target.put(key, raw);
        }
    }

    private static List<String> stringList(Object raw) {
        if (raw == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        if (raw instanceof Iterable<?> values) {
            for (Object item : values) {
                if (item != null && !String.valueOf(item).isBlank()) {
                    result.add(String.valueOf(item).trim());
                }
            }
        } else if (raw instanceof String text) {
            for (String item : text.split(",")) {
                if (!item.isBlank()) {
                    result.add(item.trim());
                }
            }
        } else if (!String.valueOf(raw).isBlank()) {
            result.add(String.valueOf(raw).trim());
        }
        return List.copyOf(result);
    }

    public record DiscoveredFeature(
            String id,
            String name,
            String version,
            String kind,
            String family,
            List<String> inputs,
            List<String> outputs,
            List<String> tags,
            Map<String, Object> metadata,
            String source,
            String className,
            String codeSource) {
        public DiscoveredFeature {
            inputs = inputs == null ? List.of() : List.copyOf(inputs);
            outputs = outputs == null ? List.of() : List.copyOf(outputs);
            tags = tags == null ? List.of() : List.copyOf(tags);
            metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
        }
    }
}
