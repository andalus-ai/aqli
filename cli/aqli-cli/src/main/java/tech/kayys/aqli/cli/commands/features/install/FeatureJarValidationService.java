package tech.kayys.aqli.cli.commands.features.install;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Coordinates validation of an inspected extension JAR.
 *
 * <p>Archive inspection and presentation are deliberately outside this service.
 * The input contains only the metadata collected by the inspector.</p>
 */
public final class FeatureJarValidationService {

    private static final String SERVICE_ENTRY =
            "META-INF/services/tech.kayys.aqli.spi.pipeline.ModelPipeline";
    private static final String ADAPTER_SERVICE_ENTRY =
            "META-INF/services/tech.kayys.aqli.spi.feature.FeatureAdapter";
    private static final String MODEL_FAMILY_SERVICE_ENTRY =
            "META-INF/services/tech.kayys.aljabr.spi.model.ModelFamilyPlugin";
    private static final String AQLI_PLUGIN_SERVICE_ENTRY =
            "META-INF/services/tech.kayys.aqli.spi.plugin.AqliPlugin";
    private static final String PLUGIN_DESCRIPTOR_ENTRY = "plugin.json";
    private static final String MANIFEST_ENTRY = "META-INF/aqli-extension.json";
    private static final String LEGACY_MANIFEST_ENTRY = "META-INF/aqli-feature.json";
    private static final Set<String> SUPPORTED_MODALITIES =
            Set.of("TEXT", "IMAGE", "AUDIO", "VIDEO", "STRUCTURED");

    private FeatureJarValidationService() {
    }

    public static Result validate(Input input) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        if (input.jarError() != null && !input.jarError().isBlank()) {
            errors.add("Extension jar is not readable: " + input.jarError());
        }

        boolean hasManifestPipelines = !objectList(input.manifest(), "pipelines").isEmpty();
        boolean hasManifestModelFamilies = !objectList(input.manifest(), "model_families").isEmpty();
        boolean hasManifestCapabilities = hasManifestPipelines || hasManifestModelFamilies
                || !objectList(input.manifest(), "capabilities").isEmpty()
                || !objectList(input.manifest(), "adapters").isEmpty();
        boolean hasNonPipelineManifestCapabilities = manifestCapabilities(input.manifest()).stream()
                .map(FeatureJarValidationService::capabilityKind)
                .anyMatch(kind -> !"pipeline".equals(kind));

        if (!input.hasServiceEntry()) {
            if (hasManifestPipelines) {
                errors.add("Extension jar declares pipelines but has no " + SERVICE_ENTRY);
            } else if (input.hasAdapterServiceEntry() || input.hasModelFamilyServiceEntry()) {
                // Adapter-only and model-family-only extensions are valid without a ModelPipeline entry.
            } else if (hasNonPipelineManifestCapabilities || hasManifestCapabilities) {
                String loadingHint = hasManifestModelFamilies
                        ? "; model-family manifests need " + MODEL_FAMILY_SERVICE_ENTRY + " to load at runtime"
                        : "; manifest-only adapters need a domain registry to load them";
                warnings.add("Extension jar has no " + SERVICE_ENTRY
                        + ", " + ADAPTER_SERVICE_ENTRY
                        + ", or " + MODEL_FAMILY_SERVICE_ENTRY
                        + loadingHint);
            } else {
                errors.add("Extension jar has no " + SERVICE_ENTRY
                        + ", " + ADAPTER_SERVICE_ENTRY
                        + ", or " + MODEL_FAMILY_SERVICE_ENTRY);
            }
        }

        FeatureServiceProviderValidator.Result serviceValidation = FeatureServiceProviderValidator.validate(
                List.of(
                        new FeatureServiceProviderValidator.ServiceEntry(
                                input.hasServiceEntry(), safe(input.providers()),
                                "Extension service provider", "Extension jar service entry has no providers"),
                        new FeatureServiceProviderValidator.ServiceEntry(
                                input.hasAdapterServiceEntry(), safe(input.adapterProviders()),
                                "Extension adapter provider", "Extension adapter service entry has no providers"),
                        new FeatureServiceProviderValidator.ServiceEntry(
                                input.hasModelFamilyServiceEntry(), safe(input.modelFamilyProviders()),
                                "Extension model-family provider", "Extension model-family service entry has no providers"),
                        new FeatureServiceProviderValidator.ServiceEntry(
                                input.hasAqliPluginServiceEntry(), safe(input.aqliPluginProviders()),
                                "Extension AqliPlugin provider", "Extension AqliPlugin service entry has no providers")),
                safeMap(input.classPresence()));
        warnings.addAll(serviceValidation.warnings());
        errors.addAll(serviceValidation.errors());

        if (hasManifestModelFamilies) {
            if (!input.hasAqliPluginServiceEntry()) {
                warnings.add("Model-family plugin jar has no " + AQLI_PLUGIN_SERVICE_ENTRY
                        + "; plugin-core cannot discover it as a detachable AqliPlugin");
            }
            if (!hasValues(input.pluginDescriptor())) {
                warnings.add("Model-family plugin jar has no " + PLUGIN_DESCRIPTOR_ENTRY
                        + "; plugin-core JarPluginLoader needs a descriptor for plugin-dir installs");
            }
        }

        FeaturePluginDescriptorValidator.Result pluginValidation = FeaturePluginDescriptorValidator.validate(
                safeMap(input.pluginDescriptor()),
                input.pluginDescriptorError(),
                safeMap(input.classPresence()),
                input.hasAqliPluginServiceEntry(),
                safe(input.aqliPluginProviders()));
        warnings.addAll(pluginValidation.warnings());
        errors.addAll(pluginValidation.errors());

        if (input.manifestError() != null && !input.manifestError().isBlank()) {
            errors.add("Extension manifest is not valid JSON: " + input.manifestError());
        } else if (!hasValues(input.manifest())) {
            warnings.add("Extension jar has no " + MANIFEST_ENTRY + " or legacy " + LEGACY_MANIFEST_ENTRY);
        } else {
            Map<String, Object> manifest = safeMap(input.manifest());
            ManifestSchemaValidator.Result schema = ManifestSchemaValidator.validate(
                    manifest, safeMap(input.classPresence()), SUPPORTED_MODALITIES);
            warnings.addAll(schema.warnings());
            errors.addAll(schema.errors());

            ManifestRuntimeCompatibilityValidator.Result compatibility =
                    ManifestRuntimeCompatibilityValidator.validate(
                            manifest,
                            new ManifestRuntimeCompatibilityValidator.RuntimeContext(
                                    input.aqliVersion(), input.javaVersion()));
            warnings.addAll(compatibility.warnings());
            errors.addAll(compatibility.errors());

            ManifestServiceProviderConsistencyValidator.Result consistency =
                    ManifestServiceProviderConsistencyValidator.validate(
                            manifest,
                            safe(input.providers()),
                            safe(input.adapterProviders()),
                            input.hasAdapterServiceEntry(),
                            safe(input.modelFamilyProviders()),
                            safe(input.aqliPluginProviders()),
                            input.hasAqliPluginServiceEntry(),
                            safeMap(input.pluginDescriptor()));
            warnings.addAll(consistency.warnings());
        }

        if (input.installLockWarnings() != null) {
            warnings.addAll(input.installLockWarnings());
        }
        if (input.strict() && errors.isEmpty() && !warnings.isEmpty()) {
            errors.addAll(warnings);
        }
        String status = errors.isEmpty() ? warnings.isEmpty() ? "ok" : "warning" : "error";
        return new Result(errors.isEmpty(), status, warnings, errors);
    }

    private static List<Map<String, Object>> manifestCapabilities(Map<String, Object> manifest) {
        List<Map<String, Object>> result = new ArrayList<>();
        addCapabilities(result, manifest, "pipelines", tech.kayys.aqli.cli.commands.features.FeatureAdapterKinds.PIPELINE);
        addCapabilities(result, manifest, "model_families", "model-family");
        addCapabilities(result, manifest, "capabilities", tech.kayys.aqli.cli.commands.features.FeatureAdapterKinds.CAPABILITY);
        addCapabilities(result, manifest, "adapters", tech.kayys.aqli.cli.commands.features.FeatureAdapterKinds.ADAPTER);
        return result;
    }

    private static void addCapabilities(
            List<Map<String, Object>> target, Map<String, Object> manifest, String source, String defaultKind) {
        for (Map<String, Object> item : objectList(manifest, source)) {
            java.util.LinkedHashMap<String, Object> capability = new java.util.LinkedHashMap<>(item);
            capability.putIfAbsent("kind", defaultKind);
            capability.put("_manifest_source", source);
            target.add(capability);
        }
    }

    private static String capabilityKind(Map<String, Object> capability) {
        String kind = firstNonBlank(value(capability, "kind"), value(capability, "type"), value(capability, "domain"));
        String source = value(capability, "_manifest_source");
        if (kind.isBlank() && "pipelines".equals(source)) {
            kind = tech.kayys.aqli.cli.commands.features.FeatureAdapterKinds.PIPELINE;
        } else if (kind.isBlank() && "model_families".equals(source)) {
            kind = "model-family";
        } else if (kind.isBlank() && "adapters".equals(source)) {
            kind = tech.kayys.aqli.cli.commands.features.FeatureAdapterKinds.ADAPTER;
        }
        return tech.kayys.aqli.cli.commands.features.FeatureAdapterKinds.normalize(kind);
    }

    private static List<Map<String, Object>> objectList(Map<String, Object> manifest, String key) {
        Object raw = manifest == null ? null : manifest.get(key);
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

    private static String value(Map<String, Object> map, String key) {
        Object raw = map == null ? null : map.get(key);
        return raw == null ? "" : String.valueOf(raw).trim();
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private static boolean hasValues(Map<String, Object> values) {
        return values != null && !values.isEmpty();
    }

    private static List<String> safe(List<String> values) {
        return values == null ? List.of() : values;
    }

    private static Map<String, Object> safeMap(Map<String, Object> values) {
        return values == null ? Map.of() : values;
    }

    public record Input(
            String jarError,
            boolean hasServiceEntry,
            List<String> providers,
            boolean hasAdapterServiceEntry,
            List<String> adapterProviders,
            boolean hasModelFamilyServiceEntry,
            List<String> modelFamilyProviders,
            boolean hasAqliPluginServiceEntry,
            List<String> aqliPluginProviders,
            Map<String, Object> pluginDescriptor,
            String pluginDescriptorError,
            Map<String, Object> manifest,
            String manifestError,
            Map<String, Boolean> classPresence,
            List<String> installLockWarnings,
            String aqliVersion,
            String javaVersion,
            boolean strict) {
    }

    public record Result(boolean valid, String status, List<String> warnings, List<String> errors) {
        public Result {
            warnings = warnings == null ? List.of() : List.copyOf(warnings);
            errors = errors == null ? List.of() : List.copyOf(errors);
        }
    }
}
