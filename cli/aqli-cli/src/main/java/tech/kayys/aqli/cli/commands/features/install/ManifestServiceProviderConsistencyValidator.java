package tech.kayys.aqli.cli.commands.features.install;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Checks consistency between manifest-declared implementations and Java service
 * provider entries discovered while inspecting an extension JAR.
 *
 * <p>The validator consumes parsed metadata only. Archive inspection and CLI
 * reporting remain owned by their respective adapters.</p>
 */
public final class ManifestServiceProviderConsistencyValidator {

    private ManifestServiceProviderConsistencyValidator() {
    }

    public static Result validate(
            Map<String, Object> manifest,
            List<String> pipelineProviders,
            List<String> adapterProviders,
            boolean hasAdapterServiceEntry,
            List<String> modelFamilyProviders,
            List<String> aqliPluginProviders,
            boolean hasAqliPluginServiceEntry,
            Map<String, Object> pluginDescriptor) {
        if (manifest == null || manifest.isEmpty() || !hasManifestCapabilities(manifest)) {
            return new Result(List.of());
        }

        List<String> warnings = new ArrayList<>();
        List<String> pipelineClasses = classes(manifest, "pipelines");
        if (!pipelineClasses.isEmpty()) {
            for (String provider : safe(pipelineProviders)) {
                if (!pipelineClasses.contains(provider)) {
                    warnings.add("Service provider is not listed in manifest pipelines: " + provider);
                }
            }
            for (String pipelineClass : pipelineClasses) {
                if (!safe(pipelineProviders).contains(pipelineClass)) {
                    warnings.add("Manifest pipeline class is not listed in service providers: " + pipelineClass);
                }
            }
        }

        List<String> capabilityClasses = capabilityClasses(manifest);
        if (!capabilityClasses.isEmpty() && hasAdapterServiceEntry) {
            for (String provider : safe(adapterProviders)) {
                if (!capabilityClasses.contains(provider)) {
                    warnings.add("Adapter service provider is not listed in manifest capabilities/adapters: " + provider);
                }
            }
        }

        List<String> modelFamilyClasses = classes(manifest, "model_families");
        if (!modelFamilyClasses.isEmpty()) {
            for (String provider : safe(modelFamilyProviders)) {
                if (!modelFamilyClasses.contains(provider)) {
                    warnings.add("Model-family service provider is not listed in manifest model_families: " + provider);
                }
            }
            for (String modelFamilyClass : modelFamilyClasses) {
                if (!safe(modelFamilyProviders).contains(modelFamilyClass)) {
                    warnings.add("Manifest model-family class is not listed in service providers: " + modelFamilyClass);
                }
            }
            for (String provider : safe(aqliPluginProviders)) {
                if (!modelFamilyClasses.contains(provider)) {
                    warnings.add("AqliPlugin service provider is not listed in manifest model_families: " + provider);
                }
            }
            for (String modelFamilyClass : modelFamilyClasses) {
                if (hasAqliPluginServiceEntry && !safe(aqliPluginProviders).contains(modelFamilyClass)) {
                    warnings.add("Manifest model-family class is not listed in AqliPlugin service providers: "
                            + modelFamilyClass);
                }
            }
            String pluginMainClass = value(pluginDescriptor, "mainClass");
            if (!pluginMainClass.isBlank() && !modelFamilyClasses.contains(pluginMainClass)) {
                warnings.add("Plugin descriptor mainClass is not listed in manifest model_families: "
                        + pluginMainClass);
            }
        }
        return new Result(warnings);
    }

    private static boolean hasManifestCapabilities(Map<String, Object> manifest) {
        return !objectList(manifest, "pipelines").isEmpty()
                || !objectList(manifest, "model_families").isEmpty()
                || !objectList(manifest, "capabilities").isEmpty()
                || !objectList(manifest, "adapters").isEmpty();
    }

    private static List<String> classes(Map<String, Object> manifest, String key) {
        List<String> result = new ArrayList<>();
        for (Map<String, Object> item : objectList(manifest, key)) {
            String className = value(item, "class");
            if (!className.isBlank()) {
                result.add(className);
            }
        }
        return List.copyOf(result);
    }

    private static List<String> capabilityClasses(Map<String, Object> manifest) {
        Set<String> result = new LinkedHashSet<>();
        for (String key : List.of("pipelines", "model_families", "capabilities", "adapters")) {
            for (Map<String, Object> item : objectList(manifest, key)) {
                String className = value(item, "class");
                if (!className.isBlank()) {
                    result.add(className);
                }
            }
        }
        return List.copyOf(result);
    }

    private static List<Map<String, Object>> objectList(Map<String, Object> manifest, String key) {
        Object raw = manifest.get(key);
        if (!(raw instanceof List<?> values)) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Object value : values) {
            if (value instanceof Map<?, ?> rawMap) {
                java.util.LinkedHashMap<String, Object> item = new java.util.LinkedHashMap<>();
                rawMap.forEach((rawKey, rawValue) -> {
                    if (rawKey != null) {
                        item.put(String.valueOf(rawKey), rawValue);
                    }
                });
                result.add(item);
            }
        }
        return List.copyOf(result);
    }

    private static List<String> safe(List<String> values) {
        return values == null ? List.of() : values;
    }

    private static String value(Map<String, Object> values, String key) {
        Object raw = values == null ? null : values.get(key);
        return raw == null ? "" : String.valueOf(raw).trim();
    }

    public record Result(List<String> warnings) {
        public Result {
            warnings = warnings == null ? List.of() : List.copyOf(warnings);
        }
    }
}
