package tech.kayys.aqli.cli.commands.features.install;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import tech.kayys.aqli.cli.commands.features.FeatureAdapterKinds;

/**
 * Validates the structural shape and local metadata rules of an extension manifest.
 *
 * <p>Cross-document checks against service providers and plugin descriptors are
 * intentionally handled by the caller. Runtime version compatibility is also
 * kept separate from this structural validator.</p>
 */
public final class ManifestSchemaValidator {
    private static final String MODEL_FAMILY_KIND = "model-family";

    private ManifestSchemaValidator() {
    }

    public static Result validate(Map<String, Object> manifest,
            Map<String, Boolean> classPresence,
            Set<String> supportedModalities) {
        List<String> warnings = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        Map<String, Boolean> knownClasses = classPresence == null ? Map.of() : classPresence;
        Set<String> modalities = supportedModalities == null ? Set.of() : Set.copyOf(supportedModalities);

        warnIfMissing(manifest, warnings, "id");
        warnIfMissing(manifest, warnings, "name");
        warnIfMissing(manifest, warnings, "version");

        String manifestId = value(manifest, "id");
        if (!manifestId.isBlank() && !isFeatureId(manifestId)) {
            warnings.add("Extension manifest id should use lowercase letters, numbers, dot, underscore, or dash: "
                    + manifestId);
        }

        List<Map<String, Object>> capabilities = capabilities(manifest);
        if (capabilities.isEmpty()) {
            warnings.add("Extension manifest has no pipelines, model_families, capabilities, or adapters");
            return new Result(warnings, errors);
        }

        Set<String> seenIds = new LinkedHashSet<>();
        Set<String> duplicateIds = new LinkedHashSet<>();
        for (int i = 0; i < capabilities.size(); i++) {
            Map<String, Object> capability = capabilities.get(i);
            String source = firstNonBlank(value(capability, "_manifest_source"), "capabilities");
            String kind = capabilityKind(capability);
            String prefix = "Extension manifest " + source + "[" + i + "]";
            String id = value(capability, "id");
            if (id.isBlank()) {
                warnings.add(prefix + " is missing 'id'");
            } else {
                String key = kind + ":" + id;
                if (!seenIds.add(key)) {
                    duplicateIds.add(key);
                }
                if (!isFeatureId(id)) {
                    warnings.add(prefix + " id should use lowercase letters, numbers, dot, underscore, or dash: " + id);
                }
            }

            String rawKind = firstNonBlank(
                    value(capability, "kind"),
                    value(capability, "type"),
                    value(capability, "domain"));
            if (!rawKind.isBlank() && !rawKind.equals(kind)) {
                warnings.add(prefix + " kind should normalize cleanly to lowercase letters, numbers, dot, or dash: "
                        + rawKind);
            }

            String className = value(capability, "class");
            if (className.isBlank()) {
                if (FeatureAdapterKinds.PIPELINE.equals(kind) || MODEL_FAMILY_KIND.equals(kind)) {
                    warnings.add(prefix + " is missing 'class'");
                }
            } else if (!FeatureJavaClassNameValidator.isValid(className)) {
                warnings.add(prefix + " class is not a valid Java class name: " + className);
            } else if (Boolean.FALSE.equals(knownClasses.get(className))) {
                warnings.add(prefix + " class not found in jar: " + className);
            }

            if (FeatureAdapterKinds.PIPELINE.equals(kind)) {
                validateModalities(capability, "inputs", prefix, modalities, warnings);
                validateModalities(capability, "outputs", prefix, modalities, warnings);
            }
        }
        duplicateIds.forEach(id -> warnings.add("Extension manifest capability id is duplicated for kind: " + id));
        return new Result(warnings, errors);
    }

    private static void validateModalities(Map<String, Object> capability, String key,
            String prefix, Set<String> supported, List<String> warnings) {
        List<String> values = stringList(capability.get(key));
        if (values.isEmpty()) {
            warnings.add(prefix + " has no '" + key + "' modalities");
            return;
        }
        for (String value : values) {
            String normalized = value.replace('-', '_').toUpperCase(Locale.ROOT);
            if (!supported.contains(normalized)) {
                warnings.add(prefix + " has unknown " + key + " modality: " + value);
            }
        }
    }

    private static List<Map<String, Object>> capabilities(Map<String, Object> manifest) {
        if (manifest == null || manifest.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        append(result, manifest, "pipelines", FeatureAdapterKinds.PIPELINE);
        append(result, manifest, "model_families", MODEL_FAMILY_KIND);
        append(result, manifest, "capabilities", FeatureAdapterKinds.CAPABILITY);
        append(result, manifest, "adapters", FeatureAdapterKinds.ADAPTER);

        Set<String> seen = new LinkedHashSet<>();
        List<Map<String, Object>> deduplicated = new ArrayList<>();
        for (Map<String, Object> capability : result) {
            String key = capabilityKind(capability) + "|" + value(capability, "id") + "|"
                    + value(capability, "class") + "|" + value(capability, "provider");
            if (seen.add(key)) {
                deduplicated.add(capability);
            }
        }
        return List.copyOf(deduplicated);
    }

    private static void append(List<Map<String, Object>> target, Map<String, Object> manifest,
            String key, String defaultKind) {
        Object raw = manifest.get(key);
        if (!(raw instanceof List<?> items)) {
            return;
        }
        for (Object item : items) {
            if (!(item instanceof Map<?, ?> rawMap)) {
                continue;
            }
            Map<String, Object> capability = new LinkedHashMap<>();
            rawMap.forEach((rawKey, rawValue) -> {
                if (rawKey != null) {
                    capability.put(String.valueOf(rawKey), rawValue);
                }
            });
            capability.putIfAbsent("kind", defaultKind);
            capability.put("_manifest_source", key);
            target.add(capability);
        }
    }

    private static String capabilityKind(Map<String, Object> capability) {
        String kind = firstNonBlank(value(capability, "kind"), value(capability, "type"),
                value(capability, "domain"));
        String source = value(capability, "_manifest_source");
        if (kind.isBlank() && "pipelines".equals(source)) {
            kind = FeatureAdapterKinds.PIPELINE;
        } else if (kind.isBlank() && "model_families".equals(source)) {
            kind = MODEL_FAMILY_KIND;
        } else if (kind.isBlank() && "adapters".equals(source)) {
            kind = FeatureAdapterKinds.ADAPTER;
        }
        return FeatureAdapterKinds.normalize(kind);
    }

    private static List<String> stringList(Object raw) {
        if (raw == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        if (raw instanceof Iterable<?> items) {
            for (Object item : items) {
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

    private static void warnIfMissing(Map<String, Object> manifest, List<String> warnings, String key) {
        if (value(manifest, key).isBlank()) {
            warnings.add("Extension manifest is missing '" + key + "'");
        }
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

    private static String firstNonBlank(String first, String second) {
        return first != null && !first.isBlank() ? first : second == null ? "" : second;
    }

    private static boolean isFeatureId(String value) {
        return value != null && value.matches("[a-z0-9][a-z0-9._-]*");
    }

    public record Result(List<String> warnings, List<String> errors) {
        public Result {
            warnings = warnings == null ? List.of() : List.copyOf(warnings);
            errors = errors == null ? List.of() : List.copyOf(errors);
        }
    }
}
