package tech.kayys.aqli.cli.commands.features;

import java.util.LinkedHashMap;
import tech.kayys.aqli.cli.commands.FeaturesCommand;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static tech.kayys.aqli.cli.commands.features.FeatureModels.*;

/**
 * Validates extension JARs, packages, plugin descriptors, service providers, and manifests.
 */
public final class FeatureValidationService {

    private FeatureValidationService() {
    }

    public static FeatureJarValidation validateArtifact(
            FeatureJarReport report,
            FeaturePackageReport packageReport,
            boolean strict) {
        FeatureJarValidation jarValidation = validateJar(report, false);
        List<String> warnings = new ArrayList<>(jarValidation.warnings());
        List<String> errors = new ArrayList<>(jarValidation.errors());
        warnings.addAll(packageJarConsistencyWarnings(packageReport, report));
        if (strict && errors.isEmpty() && !warnings.isEmpty()) {
            errors.addAll(warnings);
        }
        String status = errors.isEmpty()
                ? warnings.isEmpty() ? "ok" : "warning"
                : "error";
        return new FeatureJarValidation(errors.isEmpty(), status, warnings, errors);
    }

    public static List<String> packageJarConsistencyWarnings(
            FeaturePackageReport packageReport,
            FeatureJarReport report) {
        if (packageReport == null || report == null || !report.hasManifest()) {
            return List.of();
        }
        List<String> warnings = new ArrayList<>();
        Map<String, Object> packageManifest = packageReport.manifest() == null
                ? Map.of()
                : packageReport.manifest();
        Map<String, Object> jarManifest = report.manifest();
        appendPackageJarFieldWarning(packageManifest, jarManifest, "id", warnings);
        appendPackageJarFieldWarning(packageManifest, jarManifest, "name", warnings);
        appendPackageJarFieldWarning(packageManifest, jarManifest, "version", warnings);
        appendPackageJarRequiresWarnings(packageManifest, jarManifest, warnings);
        Map<String, Object> artifact = FeatureInspectionService.packageJarArtifact(packageManifest);
        String expectedManifest = FeatureManifestSupport.manifestValue(artifact, "manifest");
        if (!expectedManifest.isBlank()
                && report.manifestEntryName() != null
                && !expectedManifest.equals(report.manifestEntryName())) {
            warnings.add("Extension package artifact manifest differs from jar manifest entry: package "
                    + expectedManifest + ", jar " + report.manifestEntryName());
        }
        return List.copyOf(warnings);
    }

    public static void appendPackageJarFieldWarning(
            Map<String, Object> packageManifest,
            Map<String, Object> jarManifest,
            String key,
            List<String> warnings) {
        String packageValue = FeatureManifestSupport.manifestValue(packageManifest, key);
        if (packageValue.isBlank()) {
            return;
        }
        String jarValue = FeatureManifestSupport.manifestValue(jarManifest, key);
        if (!packageValue.equals(jarValue)) {
            warnings.add("Extension package " + key + " differs from jar manifest " + key + ": package "
                    + packageValue + ", jar " + FeatureSupport.firstNonBlank(jarValue, "<blank>"));
        }
    }

    public static void appendPackageJarRequiresWarnings(
            Map<String, Object> packageManifest,
            Map<String, Object> jarManifest,
            List<String> warnings) {
        Map<String, String> packageRequires = FeatureSupport.stringMap(packageManifest.get("requires"));
        if (packageRequires.isEmpty()) {
            return;
        }
        Map<String, String> jarRequires = FeatureSupport.stringMap(jarManifest.get("requires"));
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
                        + packageValue + ", jar " + FeatureSupport.firstNonBlank(jarValue, "<blank>"));
            }
        }
    }

    public static FeatureJarValidation validateJar(FeatureJarReport report, boolean strict) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        if (report.error() != null && !report.error().isBlank()) {
            errors.add("Extension jar is not readable: " + report.error());
        }
        boolean hasManifestPipelines = report.hasManifest() && !FeatureManifestSupport.manifestPipelines(report.manifest()).isEmpty();
        boolean hasManifestModelFamilies = report.hasManifest() && !FeatureManifestSupport.manifestModelFamilies(report.manifest()).isEmpty();
        List<Map<String, Object>> manifestCapabilities = report.hasManifest()
                ? FeatureManifestSupport.manifestCapabilities(report.manifest())
                : List.of();
        boolean hasManifestCapabilities = !manifestCapabilities.isEmpty();
        boolean hasNonPipelineManifestCapabilities = manifestCapabilities.stream()
                .map(FeatureManifestSupport::manifestCapabilityKind)
                .anyMatch(kind -> !FeaturesCommand.FeatureAdapterKinds.PIPELINE.equals(kind));
        if (!report.hasServiceEntry()) {
            if (hasManifestPipelines) {
                errors.add("Extension jar declares pipelines but has no " + FeatureConstants.SERVICE_ENTRY);
            } else if (report.hasAdapterServiceEntry() || report.hasModelFamilyServiceEntry()) {
                // Adapter-only and model-family-only extensions are valid without a ModelPipeline service entry.
            } else if (hasNonPipelineManifestCapabilities || hasManifestCapabilities) {
                String loadingHint = hasManifestModelFamilies
                        ? "; model-family manifests need " + FeatureConstants.MODEL_FAMILY_SERVICE_ENTRY + " to load at runtime"
                        : "; manifest-only adapters need a domain registry to load them";
                warnings.add("Extension jar has no " + FeatureConstants.SERVICE_ENTRY
                        + ", " + FeatureConstants.ADAPTER_SERVICE_ENTRY
                        + ", or " + FeatureConstants.MODEL_FAMILY_SERVICE_ENTRY
                        + loadingHint);
            } else {
                errors.add("Extension jar has no " + FeatureConstants.SERVICE_ENTRY
                        + ", " + FeatureConstants.ADAPTER_SERVICE_ENTRY
                        + ", or " + FeatureConstants.MODEL_FAMILY_SERVICE_ENTRY);
            }
        } else if (report.providers().isEmpty()) {
            errors.add("Extension jar service entry has no providers");
        } else {
            validateServiceProviders(report.providers(), report.classPresence(),
                    "Extension service provider", warnings, errors);
        }
        if (report.hasAdapterServiceEntry()) {
            if (report.adapterProviders().isEmpty()) {
                errors.add("Extension adapter service entry has no providers");
            } else {
                validateServiceProviders(report.adapterProviders(), report.classPresence(),
                        "Extension adapter provider", warnings, errors);
            }
        }
        if (report.hasModelFamilyServiceEntry()) {
            if (report.modelFamilyProviders().isEmpty()) {
                errors.add("Extension model-family service entry has no providers");
            } else {
                validateServiceProviders(report.modelFamilyProviders(), report.classPresence(),
                        "Extension model-family provider", warnings, errors);
            }
        }
        if (report.hasAqliPluginServiceEntry()) {
            if (report.aqliPluginProviders().isEmpty()) {
                errors.add("Extension AqliPlugin service entry has no providers");
            } else {
                validateServiceProviders(report.aqliPluginProviders(), report.classPresence(),
                        "Extension AqliPlugin provider", warnings, errors);
            }
        }
        if (hasManifestModelFamilies) {
            if (!report.hasAqliPluginServiceEntry()) {
                warnings.add("Model-family plugin jar has no " + FeatureConstants.AQLI_PLUGIN_SERVICE_ENTRY
                        + "; plugin-core cannot discover it as a detachable AqliPlugin");
            }
            if (!report.hasPluginDescriptor()) {
                warnings.add("Model-family plugin jar has no " + FeatureConstants.PLUGIN_DESCRIPTOR_ENTRY
                        + "; plugin-core JarPluginLoader needs a descriptor for plugin-dir installs");
            }
        }
        validatePluginDescriptor(report, warnings, errors);
        if (report.manifestError() != null && !report.manifestError().isBlank()) {
            errors.add("Extension manifest is not valid JSON: " + report.manifestError());
        } else if (!report.hasManifest()) {
            warnings.add("Extension jar has no " + FeatureConstants.MANIFEST_ENTRY + " or legacy " + FeatureConstants.LEGACY_MANIFEST_ENTRY);
        } else {
            validateManifest(report, warnings, errors);
        }
        if (report.installLockWarnings() != null && !report.installLockWarnings().isEmpty()) {
            warnings.addAll(report.installLockWarnings());
        }
        if (strict && errors.isEmpty() && !warnings.isEmpty()) {
            errors.addAll(warnings);
        }
        String status = errors.isEmpty()
                ? warnings.isEmpty() ? "ok" : "warning"
                : "error";
        return new FeatureJarValidation(errors.isEmpty(), status, warnings, errors);
    }

    public static void validatePluginDescriptor(
            FeatureJarReport report,
            List<String> warnings,
            List<String> errors) {
        if (report.pluginDescriptorError() != null && !report.pluginDescriptorError().isBlank()) {
            errors.add("Plugin descriptor is not valid JSON: " + report.pluginDescriptorError());
            return;
        }
        if (!report.hasPluginDescriptor()) {
            return;
        }
        Map<String, Object> descriptor = report.pluginDescriptor();
        String id = FeatureManifestSupport.manifestValue(descriptor, "id");
        if (id.isBlank()) {
            warnings.add("Plugin descriptor is missing 'id'");
        }
        String mainClass = FeatureManifestSupport.manifestValue(descriptor, "mainClass");
        if (mainClass.isBlank()) {
            warnings.add("Plugin descriptor is missing 'mainClass'");
        } else if (!FeatureSupport.isJavaClassName(mainClass)) {
            errors.add("Plugin descriptor mainClass is not a valid Java class name: " + mainClass);
        } else if (Boolean.FALSE.equals(report.classPresence().get(mainClass))) {
            errors.add("Plugin descriptor mainClass not found in jar: " + mainClass);
        }
        if (!mainClass.isBlank()
                && report.hasAqliPluginServiceEntry()
                && !report.aqliPluginProviders().contains(mainClass)) {
            warnings.add("Plugin descriptor mainClass is not listed in AqliPlugin service providers: " + mainClass);
        }
    }

    public static void validateServiceProviders(
            List<String> providers,
            Map<String, Boolean> classPresence,
            String label,
            List<String> warnings,
            List<String> errors) {
        Set<String> seen = new LinkedHashSet<>();
        Set<String> duplicates = new LinkedHashSet<>();
        for (String provider : providers) {
            if (!seen.add(provider)) {
                duplicates.add(provider);
            }
            if (!FeatureSupport.isJavaClassName(provider)) {
                errors.add(label + " is not a valid Java class name: " + provider);
            } else if (Boolean.FALSE.equals(classPresence.get(provider))) {
                errors.add(label + " class not found in jar: " + provider);
            }
        }
        duplicates.forEach(provider -> warnings.add(label + " is duplicated: " + provider));
    }

    public static void validateManifest(
            FeatureJarReport report,
            List<String> warnings,
            List<String> errors) {
        Map<String, Object> manifest = report.manifest();
        warnIfMissing(manifest, warnings, "id");
        warnIfMissing(manifest, warnings, "name");
        warnIfMissing(manifest, warnings, "version");
        String featureId = FeatureManifestSupport.manifestValue(manifest, "id");
        if (!featureId.isBlank() && !FeatureSupport.isFeatureId(featureId)) {
            warnings.add("Extension manifest id should use lowercase letters, numbers, dot, underscore, or dash: " + featureId);
        }
        validateManifestRequires(manifest, warnings, errors);
        List<Map<String, Object>> capabilities = FeatureManifestSupport.manifestCapabilities(manifest);
        if (capabilities.isEmpty()) {
            warnings.add("Extension manifest has no pipelines, model_families, capabilities, or adapters");
            return;
        }
        validateManifestCapabilities(capabilities, report, warnings);
        List<String> pipelineClasses = FeatureManifestSupport.manifestPipelineClasses(manifest);
        if (!pipelineClasses.isEmpty()) {
            for (String provider : report.providers()) {
                if (!pipelineClasses.contains(provider)) {
                    warnings.add("Service provider is not listed in manifest pipelines: " + provider);
                }
            }
            for (String pipelineClass : pipelineClasses) {
                if (!report.providers().contains(pipelineClass)) {
                    warnings.add("Manifest pipeline class is not listed in service providers: " + pipelineClass);
                }
            }
        }
        List<String> capabilityClasses = FeatureManifestSupport.manifestCapabilityClasses(manifest);
        if (!capabilityClasses.isEmpty() && report.hasAdapterServiceEntry()) {
            for (String provider : report.adapterProviders()) {
                if (!capabilityClasses.contains(provider)) {
                    warnings.add("Adapter service provider is not listed in manifest capabilities/adapters: " + provider);
                }
            }
        }
        List<String> modelFamilyClasses = FeatureManifestSupport.manifestModelFamilyClasses(manifest);
        if (!modelFamilyClasses.isEmpty()) {
            for (String provider : report.modelFamilyProviders()) {
                if (!modelFamilyClasses.contains(provider)) {
                    warnings.add("Model-family service provider is not listed in manifest model_families: " + provider);
                }
            }
            for (String modelFamilyClass : modelFamilyClasses) {
                if (!report.modelFamilyProviders().contains(modelFamilyClass)) {
                    warnings.add("Manifest model-family class is not listed in service providers: " + modelFamilyClass);
                }
            }
            for (String provider : report.aqliPluginProviders()) {
                if (!modelFamilyClasses.contains(provider)) {
                    warnings.add("AqliPlugin service provider is not listed in manifest model_families: " + provider);
                }
            }
            for (String modelFamilyClass : modelFamilyClasses) {
                if (report.hasAqliPluginServiceEntry()
                        && !report.aqliPluginProviders().contains(modelFamilyClass)) {
                    warnings.add("Manifest model-family class is not listed in AqliPlugin service providers: "
                            + modelFamilyClass);
                }
            }
            String pluginMainClass = FeatureManifestSupport.manifestValue(report.pluginDescriptor(), "mainClass");
            if (!pluginMainClass.isBlank() && !modelFamilyClasses.contains(pluginMainClass)) {
                warnings.add("Plugin descriptor mainClass is not listed in manifest model_families: "
                        + pluginMainClass);
            }
        }
    }

    public static void validateManifestRequires(
            Map<String, Object> manifest,
            List<String> warnings,
            List<String> errors) {
        Object rawRequires = manifest == null ? null : manifest.get("requires");
        if (rawRequires == null) {
            warnings.add("Extension manifest has no 'requires' compatibility metadata");
            return;
        }
        if (!(rawRequires instanceof Map<?, ?> rawMap)) {
            warnings.add("Extension manifest 'requires' should be an object");
            return;
        }

        Map<String, Object> requires = new LinkedHashMap<>();
        rawMap.forEach((key, value) -> {
            if (key != null) {
                requires.put(String.valueOf(key).trim(), value);
            }
        });
        FeatureRuntimeContext runtime = FeatureSupport.runtimeCompatibilityContext();
        boolean hasAqliRequirement = false;
        hasAqliRequirement |= validateVersionRequirement(
                requires, "aqli", runtime.aqliVersion(), "Aqli", warnings, errors);
        hasAqliRequirement |= validateVersionRequirement(
                requires, "aqli_runtime", runtime.aqliVersion(), "Aqli runtime", warnings, errors);
        hasAqliRequirement |= validateVersionRequirement(
                requires, "aqli_cli", runtime.aqliVersion(), "Aqli CLI", warnings, errors);
        hasAqliRequirement |= validateVersionRequirement(
                requires, "aqli_spi", runtime.aqliVersion(), "Aqli SPI", warnings, errors);
        if (!hasAqliRequirement) {
            warnings.add("Extension manifest 'requires' does not declare Aqli runtime or SPI compatibility");
        }
        validateVersionRequirement(requires, "java", runtime.javaVersion(), "Java", warnings, errors);
    }

    public static boolean validateVersionRequirement(
            Map<String, Object> requires,
            String key,
            String actual,
            String label,
            List<String> warnings,
            List<String> errors) {
        if (requires == null || !requires.containsKey(key)) {
            return false;
        }
        String requirement = String.valueOf(requires.get(key) == null ? "" : requires.get(key)).trim();
        if (requirement.isBlank()) {
            warnings.add("Extension manifest requires." + key + " is blank");
            return true;
        }
        VersionRequirementCheck check = FeatureSupport.checkVersionRequirement(actual, requirement);
        if (!check.understood()) {
            warnings.add("Extension requires " + key + " version '" + requirement
                    + "' but Aqli could not parse this constraint; current " + label + " version is " + actual);
        } else if (!check.compatible()) {
            errors.add("Extension requires " + key + " " + requirement
                    + " but current " + label + " version is " + actual);
        }
        return true;
    }

    public static void validateManifestPipelines(
            List<Map<String, Object>> pipelines,
            FeatureJarReport report,
            List<String> warnings) {
        validateManifestCapabilities(pipelines, report, warnings);
    }

    public static void validateManifestCapabilities(
            List<Map<String, Object>> capabilities,
            FeatureJarReport report,
            List<String> warnings) {
        Set<String> pipelineIds = new LinkedHashSet<>();
        Set<String> duplicateIds = new LinkedHashSet<>();
        for (int i = 0; i < capabilities.size(); i++) {
            Map<String, Object> capability = capabilities.get(i);
            String source = FeatureSupport.firstNonBlank(FeatureManifestSupport.manifestValue(capability, "_manifest_source"), "capabilities");
            String kind = FeatureManifestSupport.manifestCapabilityKind(capability);
            String prefix = "Extension manifest " + source + "[" + i + "]";
            String id = FeatureManifestSupport.manifestValue(capability, "id");
            if (id.isBlank()) {
                warnings.add(prefix + " is missing 'id'");
            } else {
                String duplicateKey = kind + ":" + id;
                if (!pipelineIds.add(duplicateKey)) {
                    duplicateIds.add(duplicateKey);
                }
                if (!FeatureSupport.isFeatureId(id)) {
                    warnings.add(prefix + " id should use lowercase letters, numbers, dot, underscore, or dash: " + id);
                }
            }
            String rawKind = FeatureSupport.firstNonBlank(
                    FeatureManifestSupport.manifestValue(capability, "kind"),
                    FeatureManifestSupport.manifestValue(capability, "type"),
                    FeatureManifestSupport.manifestValue(capability, "domain"));
            if (!rawKind.isBlank() && !rawKind.equals(kind)) {
                warnings.add(prefix + " kind should normalize cleanly to lowercase letters, numbers, dot, or dash: " + rawKind);
            }
            String className = FeatureManifestSupport.manifestValue(capability, "class");
            if (className.isBlank()) {
                if (FeaturesCommand.FeatureAdapterKinds.PIPELINE.equals(kind) || FeatureConstants.MODEL_FAMILY_KIND.equals(kind)) {
                    warnings.add(prefix + " is missing 'class'");
                }
            } else if (!FeatureSupport.isJavaClassName(className)) {
                warnings.add(prefix + " class is not a valid Java class name: " + className);
            } else if (Boolean.FALSE.equals(report.classPresence().get(className))) {
                warnings.add(prefix + " class not found in jar: " + className);
            }
            if (FeaturesCommand.FeatureAdapterKinds.PIPELINE.equals(kind)) {
                validateManifestModalities(capability, "inputs", prefix, warnings);
                validateManifestModalities(capability, "outputs", prefix, warnings);
            }
        }
        duplicateIds.forEach(id -> warnings.add("Extension manifest capability id is duplicated for kind: " + id));
    }

    public static void validateManifestModalities(
            Map<String, Object> pipeline,
            String key,
            String prefix,
            List<String> warnings) {
        List<String> values = FeatureManifestSupport.manifestStringList(pipeline.get(key));
        if (values.isEmpty()) {
            warnings.add(prefix + " has no '" + key + "' modalities");
            return;
        }
        for (String value : values) {
            String normalized = value.replace('-', '_').toUpperCase(Locale.ROOT);
            try {
                FeaturesCommand.ModalityType.valueOf(normalized);
            } catch (IllegalArgumentException e) {
                warnings.add(prefix + " has unknown " + key + " modality: " + value);
            }
        }
    }

    public static void warnIfMissing(Map<String, Object> manifest, List<String> warnings, String key) {
        if (FeatureManifestSupport.manifestValue(manifest, key).isBlank()) {
            warnings.add("Extension manifest is missing '" + key + "'");
        }
    }

}
