package tech.kayys.aqli.cli.commands.features;

import tech.kayys.aqli.cli.commands.FeaturesCommand;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static tech.kayys.aqli.cli.commands.features.FeatureModels.*;

/**
 * Generates deterministic AOT / native-image extension index metadata.
 */
public final class FeatureExtensionIndexService {

    private FeatureExtensionIndexService() {
    }

    public static Map<String, Object> extensionIndex(FeatureDoctorReport report, boolean strict) {
        Map<String, Object> index = new LinkedHashMap<>();
        index.put("schema_version", 1);
        index.put("type", "aqli_extension_index");
        index.put("created_at", Instant.now().toString());
        index.put("strict", strict);
        index.put("runtime", FeatureSupport.runtimeCompatibilityContext().toMap());
        index.put("native_image", nativeImageIndexHints());
        Map<String, Object> serviceContracts = new LinkedHashMap<>();
        serviceContracts.put("model_pipeline", FeatureConstants.SERVICE_ENTRY);
        serviceContracts.put("feature_adapter", FeatureConstants.ADAPTER_SERVICE_ENTRY);
        serviceContracts.put("model_family_plugin", FeatureConstants.MODEL_FAMILY_SERVICE_ENTRY);
        serviceContracts.put("aqli_plugin", FeatureConstants.AQLI_PLUGIN_SERVICE_ENTRY);
        serviceContracts.put("plugin_descriptor", FeatureConstants.PLUGIN_DESCRIPTOR_ENTRY);
        index.put("service_contracts", serviceContracts);
        index.put("roots", report.roots().stream().map(FeatureRootReport::toMap).toList());
        index.put("summary", report.validationSummary(strict).toMap());
        index.put("collisions", report.collisionReport().toMap());
        index.put("jars", report.jars().stream()
                .map(jar -> extensionIndexJar(jar, strict))
                .toList());
        return index;
    }

    public static Map<String, Object> nativeImageIndexHints() {
        Map<String, Object> hints = new LinkedHashMap<>();
        hints.put("mode", "ahead-of-time");
        hints.put("dynamic_runtime_loading", false);
        hints.put("jvm_dynamic_loading", true);
        hints.put("build_time_requirement", "include extension jars on the native-image build classpath");
        hints.put("service_loader_entries", List.of(
                FeatureConstants.SERVICE_ENTRY,
                FeatureConstants.ADAPTER_SERVICE_ENTRY,
                FeatureConstants.MODEL_FAMILY_SERVICE_ENTRY,
                FeatureConstants.AQLI_PLUGIN_SERVICE_ENTRY));
        hints.put("plugin_descriptor_entry", FeatureConstants.PLUGIN_DESCRIPTOR_ENTRY);
        hints.put("note", "The index is manifest/service metadata only; extension-specific reflection or native libraries remain the extension author's responsibility.");
        return hints;
    }

    public static Map<String, Object> extensionIndexJar(FeatureJarReport jar, boolean strict) {
        FeatureJarValidation validation = FeatureValidationService.validateJar(jar, strict);
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("path", jar.path());
        value.put("status", validation.status());
        value.put("valid", validation.valid());
        putFileDigest(value, jar.path());
        Map<String, Object> serviceEntries = new LinkedHashMap<>();
        serviceEntries.put(FeatureConstants.SERVICE_ENTRY, jar.providers());
        serviceEntries.put(FeatureConstants.ADAPTER_SERVICE_ENTRY, jar.adapterProviders());
        serviceEntries.put(FeatureConstants.MODEL_FAMILY_SERVICE_ENTRY, jar.modelFamilyProviders());
        serviceEntries.put(FeatureConstants.AQLI_PLUGIN_SERVICE_ENTRY, jar.aqliPluginProviders());
        value.put("service_entries", serviceEntries);
        value.put("providers", jar.providers());
        value.put("adapter_providers", jar.adapterProviders());
        value.put("model_family_providers", jar.modelFamilyProviders());
        value.put("aqli_plugin_providers", jar.aqliPluginProviders());
        if (validation.warnings() != null && !validation.warnings().isEmpty()) {
            value.put("warnings", validation.warnings());
        }
        if (validation.errors() != null && !validation.errors().isEmpty()) {
            value.put("errors", validation.errors());
        }
        Map<String, Object> manifest = jar.manifest();
        if (jar.hasManifest()) {
            value.put("extension", extensionIdentity(manifest));
            value.put("requires", manifest.getOrDefault("requires", Map.of()));
            value.put("manifest_entry", jar.manifestEntryName());
            if (manifest.containsKey("services")) {
                value.put("manifest_services", manifest.get("services"));
            }
            List<Map<String, Object>> capabilities = FeatureManifestSupport.manifestCapabilities(manifest).stream()
                    .map(FeatureExtensionIndexService::extensionIndexCapability)
                    .toList();
            value.put("pipelines", capabilities.stream()
                    .filter(capability -> FeaturesCommand.FeatureAdapterKinds.PIPELINE.equals(FeatureManifestSupport.manifestValue(capability, "kind")))
                    .toList());
            value.put("model_families", capabilities.stream()
                    .filter(capability -> FeatureConstants.MODEL_FAMILY_KIND.equals(FeatureManifestSupport.manifestValue(capability, "kind")))
                    .toList());
            value.put("capabilities", capabilities.stream()
                    .filter(capability -> !FeaturesCommand.FeatureAdapterKinds.PIPELINE.equals(FeatureManifestSupport.manifestValue(capability, "kind")))
                    .filter(capability -> !FeatureConstants.MODEL_FAMILY_KIND.equals(FeatureManifestSupport.manifestValue(capability, "kind")))
                    .toList());
        } else if (jar.manifestError() != null && !jar.manifestError().isBlank()) {
            value.put("manifest_error", jar.manifestError());
        }
        if (jar.hasPluginDescriptor()) {
            value.put("plugin_descriptor_entry", jar.pluginDescriptorEntryName());
            value.put("plugin_descriptor", jar.pluginDescriptor());
        } else if (jar.pluginDescriptorError() != null && !jar.pluginDescriptorError().isBlank()) {
            value.put("plugin_descriptor_error", jar.pluginDescriptorError());
        }
        if (jar.hasInstallLock()) {
            value.put("install_lock", jar.installLock());
        }
        if (jar.installLockWarnings() != null && !jar.installLockWarnings().isEmpty()) {
            value.put("install_lock_warnings", jar.installLockWarnings());
        }
        if (jar.error() != null && !jar.error().isBlank()) {
            value.put("error", jar.error());
        }
        return value;
    }

    public static Map<String, Object> extensionIdentity(Map<String, Object> manifest) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("id", FeatureManifestSupport.manifestValue(manifest, "id"));
        value.put("name", FeatureManifestSupport.manifestValue(manifest, "name"));
        value.put("version", FeatureManifestSupport.manifestValue(manifest, "version"));
        value.put("source", FeatureManifestSupport.manifestValue(manifest, "source"));
        return value;
    }

    public static Map<String, Object> extensionIndexCapability(Map<String, Object> capability) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("source", FeatureSupport.firstNonBlank(FeatureManifestSupport.manifestValue(capability, "_manifest_source"), "capabilities"));
        value.put("id", FeatureManifestSupport.manifestValue(capability, "id"));
        value.put("kind", FeatureManifestSupport.manifestCapabilityKind(capability));
        value.put("class", FeatureManifestSupport.manifestValue(capability, "class"));
        value.put("family", FeatureManifestSupport.manifestValue(capability, "family"));
        value.put("inputs", FeatureManifestSupport.manifestStringList(capability.get("inputs")));
        value.put("outputs", FeatureManifestSupport.manifestStringList(capability.get("outputs")));
        List<String> formats = FeatureManifestSupport.manifestStringList(capability.get("formats"));
        String format = FeatureManifestSupport.manifestValue(capability, "format");
        if (!format.isBlank()) {
            List<String> mergedFormats = new ArrayList<>(formats);
            mergedFormats.add(format);
            formats = FeatureScaffoldService.normalizeScaffoldTokens(mergedFormats, List.of());
        }
        value.put("formats", formats);
        value.put("targets", FeatureManifestSupport.manifestStringList(capability.get("targets")));
        String provider = FeatureManifestSupport.manifestValue(capability, "provider");
        if (!provider.isBlank()) {
            value.put("provider", provider);
        }
        if (FeatureConstants.MODEL_FAMILY_KIND.equals(FeatureManifestSupport.manifestCapabilityKind(capability))) {
            value.put("model_types", FeatureManifestSupport.manifestStringList(capability.get("model_types")));
            value.put("architecture_classes", FeatureManifestSupport.manifestStringList(capability.get("architecture_classes")));
            value.put("model_family_capabilities", FeatureManifestSupport.manifestStringList(capability.get("capabilities")));
            String tokenizerKind = FeatureManifestSupport.manifestValue(capability, "tokenizer_kind");
            if (!tokenizerKind.isBlank()) {
                value.put("tokenizer_kind", tokenizerKind);
            }
            List<String> tokenizerKinds = FeatureManifestSupport.manifestStringList(capability.get("tokenizer_kinds"));
            if (tokenizerKinds.isEmpty() && !tokenizerKind.isBlank()) {
                tokenizerKinds = List.of(tokenizerKind);
            }
            if (!tokenizerKinds.isEmpty()) {
                value.put("tokenizer_kinds", tokenizerKinds);
            }
            String bundleProfile = FeatureManifestSupport.manifestValue(capability, "bundle_profile");
            if (!bundleProfile.isBlank()) {
                value.put("bundle_profile", bundleProfile);
            }
        }
        return value;
    }

    public static void putFileDigest(Map<String, Object> value, String path) {
        try {
            Path jar = FeatureSupport.normalize(Path.of(path));
            if (Files.isRegularFile(jar)) {
                value.put("size_bytes", Files.size(jar));
                value.put("sha256", FeatureSupport.sha256(jar));
            }
        } catch (Exception e) {
            value.put("digest_error", e.getMessage());
        }
    }

}
