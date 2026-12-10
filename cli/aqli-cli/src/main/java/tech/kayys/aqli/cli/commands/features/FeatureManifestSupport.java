package tech.kayys.aqli.cli.commands.features;

import java.nio.file.Path;
import com.fasterxml.jackson.databind.ObjectMapper;
import tech.kayys.aqli.cli.commands.FeaturesCommand;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarFile;

import static tech.kayys.aqli.cli.commands.features.FeatureModels.*;

/**
 * Helpers for reading extension manifests, plugin descriptors, service entries, and tokenizer metadata.
 */
public final class FeatureManifestSupport {

    private FeatureManifestSupport() {
    }

    public static List<String> normalizeTags(
            List<String> configured,
            String family,
            String providerHint,
            String formatHint,
            String... extraHints) {
        Set<String> values = new LinkedHashSet<>();
        addTag(values, family);
        addTag(values, providerHint);
        addTag(values, formatHint);
        if (extraHints != null) {
            for (String extraHint : extraHints) {
                addTag(values, extraHint);
            }
        }
        if (configured != null) {
            configured.forEach(value -> addTag(values, value));
        }
        values.add("external-extension");
        return List.copyOf(values);
    }

    public static void addTag(Set<String> tags, String value) {
        if (value == null) {
            return;
        }
        for (String part : value.split(",")) {
            String tag = normalizeHint(part);
            if (!tag.isBlank()) {
                tags.add(tag);
            }
        }
    }

    public static String normalizeHint(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }


    public static boolean hasTokenizerMetadata(Map<String, Object> entry) {
        return entry != null
                && (!FeatureSupport.stringValue(entry.get("plugin_tokenizer_kind")).isBlank()
                || !manifestStringList(entry.get("plugin_tokenizer_kinds")).isEmpty()
                || !FeatureSupport.stringValue(entry.get("plugin_tokenizer_metadata_status")).isBlank()
                || !FeatureSupport.stringValue(entry.get("plugin_tokenizer_metadata_pending_reason")).isBlank()
                || !manifestStringList(entry.get("model_family_tokenizer_kinds")).isEmpty()
                || !manifestStringList(entry.get("model_family_tokenizer_metadata_statuses")).isEmpty()
                || !FeatureSupport.objectMap(entry.get("model_family_tokenizer_metadata_pending_reasons")).isEmpty()
                || !FeatureSupport.stringValue(entry.get("tokenizer_kind")).isBlank()
                || !manifestStringList(entry.get("tokenizer_kinds")).isEmpty()
                || !FeatureSupport.stringValue(entry.get("tokenizer_metadata_status")).isBlank()
                || !FeatureSupport.stringValue(entry.get("tokenizer_metadata_pending_reason")).isBlank());
    }

    public static boolean tokenizerMetadataMatches(Map<String, Object> left, Map<String, Object> right) {
        return FeatureSupport.stringValue(left.get("plugin_tokenizer_kind")).equals(FeatureSupport.stringValue(right.get("plugin_tokenizer_kind")))
                && manifestStringList(left.get("plugin_tokenizer_kinds")).equals(manifestStringList(right.get("plugin_tokenizer_kinds")))
                && FeatureSupport.stringValue(left.get("plugin_tokenizer_metadata_status")).equals(FeatureSupport.stringValue(right.get("plugin_tokenizer_metadata_status")))
                && FeatureSupport.stringValue(left.get("plugin_tokenizer_metadata_pending_reason")).equals(FeatureSupport.stringValue(right.get("plugin_tokenizer_metadata_pending_reason")))
                && manifestStringList(left.get("model_family_tokenizer_kinds")).equals(manifestStringList(right.get("model_family_tokenizer_kinds")))
                && manifestStringList(left.get("model_family_tokenizer_metadata_statuses")).equals(manifestStringList(right.get("model_family_tokenizer_metadata_statuses")))
                && FeatureSupport.objectMap(left.get("model_family_tokenizer_metadata_pending_reasons")).equals(FeatureSupport.objectMap(right.get("model_family_tokenizer_metadata_pending_reasons")))
                && FeatureSupport.stringValue(left.get("tokenizer_kind")).equals(FeatureSupport.stringValue(right.get("tokenizer_kind")))
                && manifestStringList(left.get("tokenizer_kinds")).equals(manifestStringList(right.get("tokenizer_kinds")))
                && FeatureSupport.stringValue(left.get("tokenizer_metadata_status")).equals(FeatureSupport.stringValue(right.get("tokenizer_metadata_status")))
                && FeatureSupport.stringValue(left.get("tokenizer_metadata_pending_reason")).equals(FeatureSupport.stringValue(right.get("tokenizer_metadata_pending_reason")));
    }

    public static String tokenizerInstallLockStatus(FeatureJarReport jar) {
        if (jar == null || !jar.hasInstallLock()) {
            return "not_applicable";
        }
        Map<String, Object> currentEntry = FeatureInstallLockService.installLockEntry(FeatureSupport.normalize(Path.of(jar.path())), jar);
        if (!hasTokenizerMetadata(currentEntry)) {
            return "not_applicable";
        }
        if (!hasTokenizerMetadata(jar.installLock())) {
            return "missing";
        }
        return tokenizerMetadataMatches(jar.installLock(), currentEntry) ? "ok" : "stale";
    }


    public static Map<String, Object> tokenizerArtifactMetadata(
            Map<String, Object> pluginDescriptor,
            Map<String, Object> manifest) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        String pluginTokenizerKind = pluginDescriptorTokenizerKind(pluginDescriptor);
        List<String> pluginTokenizerKinds = pluginDescriptorTokenizerKinds(pluginDescriptor);
        String pluginTokenizerMetadataStatus = pluginDescriptorTokenizerMetadataStatus(pluginDescriptor);
        String pluginTokenizerMetadataPendingReason = pluginDescriptorTokenizerMetadataPendingReason(pluginDescriptor);
        metadata.put("plugin_tokenizer_kind", pluginTokenizerKind);
        metadata.put("plugin_tokenizer_kinds", pluginTokenizerKinds);
        metadata.put("plugin_tokenizer_metadata_status", pluginTokenizerMetadataStatus);
        metadata.put("plugin_tokenizer_metadata_pending_reason", pluginTokenizerMetadataPendingReason);
        List<String> modelFamilyTokenizerKinds = manifestModelFamilyTokenizerKinds(manifest);
        List<String> modelFamilyTokenizerMetadataStatuses = manifestModelFamilyTokenizerMetadataStatuses(manifest);
        Map<String, Object> modelFamilyTokenizerMetadataPendingReasons =
                manifestModelFamilyTokenizerMetadataPendingReasons(manifest);
        List<String> tokenizerKinds = FeatureSupport.orderedDistinctStrings(FeatureSupport.mergeLists(pluginTokenizerKinds, modelFamilyTokenizerKinds));
        metadata.put("model_family_tokenizer_kinds", modelFamilyTokenizerKinds);
        metadata.put("model_family_tokenizer_metadata_statuses", modelFamilyTokenizerMetadataStatuses);
        metadata.put("model_family_tokenizer_metadata_pending_reasons", modelFamilyTokenizerMetadataPendingReasons);
        metadata.put("tokenizer_kind", tokenizerKinds.isEmpty() ? "" : tokenizerKinds.get(0));
        metadata.put("tokenizer_kinds", tokenizerKinds);
        metadata.put("tokenizer_metadata_status", tokenizerMetadataStatus(
                pluginTokenizerMetadataStatus,
                modelFamilyTokenizerMetadataStatuses,
                tokenizerKinds));
        metadata.put("tokenizer_metadata_pending_reason", tokenizerMetadataPendingReason(
                pluginTokenizerMetadataPendingReason,
                modelFamilyTokenizerMetadataPendingReasons));
        return metadata;
    }

    public static String pluginDescriptorTokenizerKind(Map<String, Object> pluginDescriptor) {
        Map<String, Object> properties = FeatureSupport.objectMap(pluginDescriptor == null ? null : pluginDescriptor.get("properties"));
        String tokenizerKind = manifestValue(properties, "tokenizerKind");
        if (!tokenizerKind.isBlank()) {
            return tokenizerKind;
        }
        List<String> tokenizerKinds = manifestStringList(properties.get("tokenizerKinds"));
        return tokenizerKinds.isEmpty() ? "" : tokenizerKinds.get(0);
    }

    public static List<String> pluginDescriptorTokenizerKinds(Map<String, Object> pluginDescriptor) {
        Map<String, Object> properties = FeatureSupport.objectMap(pluginDescriptor == null ? null : pluginDescriptor.get("properties"));
        List<String> tokenizerKinds = new ArrayList<>();
        String tokenizerKind = manifestValue(properties, "tokenizerKind");
        if (!tokenizerKind.isBlank()) {
            tokenizerKinds.add(tokenizerKind);
        }
        tokenizerKinds.addAll(manifestStringList(properties.get("tokenizerKinds")));
        return FeatureSupport.orderedDistinctStrings(tokenizerKinds);
    }

    public static String pluginDescriptorTokenizerMetadataStatus(Map<String, Object> pluginDescriptor) {
        Map<String, Object> properties = FeatureSupport.objectMap(pluginDescriptor == null ? null : pluginDescriptor.get("properties"));
        String status = normalizeTokenizerMetadataStatusToken(manifestValue(properties, "tokenizerMetadataStatus"));
        if (!status.isBlank()) {
            return status;
        }
        return pluginDescriptorTokenizerKinds(pluginDescriptor).isEmpty() ? "" : "ready";
    }

    public static String pluginDescriptorTokenizerMetadataPendingReason(Map<String, Object> pluginDescriptor) {
        Map<String, Object> properties = FeatureSupport.objectMap(pluginDescriptor == null ? null : pluginDescriptor.get("properties"));
        return manifestValue(properties, "tokenizerMetadataPendingReason");
    }

    public static List<String> manifestModelFamilyTokenizerKinds(Map<String, Object> manifest) {
        List<String> tokenizerKinds = new ArrayList<>();
        for (Map<String, Object> family : manifestModelFamilies(manifest)) {
            String tokenizerKind = manifestValue(family, "tokenizer_kind");
            if (!tokenizerKind.isBlank()) {
                tokenizerKinds.add(tokenizerKind);
            }
            tokenizerKinds.addAll(manifestStringList(family.get("tokenizer_kinds")));
        }
        return FeatureSupport.orderedDistinctStrings(tokenizerKinds);
    }

    public static List<String> manifestModelFamilyTokenizerMetadataStatuses(Map<String, Object> manifest) {
        List<String> statuses = new ArrayList<>();
        for (Map<String, Object> family : manifestModelFamilies(manifest)) {
            String status = normalizeTokenizerMetadataStatusToken(manifestValue(family, "tokenizer_metadata_status"));
            if (status.isBlank()
                    && (!manifestValue(family, "tokenizer_kind").isBlank()
                    || !manifestStringList(family.get("tokenizer_kinds")).isEmpty())) {
                status = "ready";
            }
            if (!status.isBlank()) {
                statuses.add(status);
            }
        }
        return FeatureSupport.orderedDistinctStrings(statuses);
    }

    public static Map<String, Object> manifestModelFamilyTokenizerMetadataPendingReasons(Map<String, Object> manifest) {
        Map<String, Object> reasons = new LinkedHashMap<>();
        int index = 0;
        for (Map<String, Object> family : manifestModelFamilies(manifest)) {
            String reason = manifestValue(family, "tokenizer_metadata_pending_reason");
            if (!reason.isBlank()) {
                String familyId = FeatureSupport.firstNonBlank(
                        manifestValue(family, "id"),
                        manifestValue(family, "class"),
                        "family_" + index);
                reasons.put(familyId, reason);
            }
            index++;
        }
        return Map.copyOf(reasons);
    }

    public static String tokenizerMetadataStatus(
            String pluginStatus,
            List<String> modelFamilyStatuses,
            List<String> tokenizerKinds) {
        if (!pluginStatus.isBlank()) {
            return pluginStatus;
        }
        if (modelFamilyStatuses != null && modelFamilyStatuses.contains("pending")) {
            return "pending";
        }
        if (modelFamilyStatuses != null && modelFamilyStatuses.contains("ready")) {
            return "ready";
        }
        return tokenizerKinds == null || tokenizerKinds.isEmpty() ? "" : "ready";
    }

    public static String tokenizerMetadataPendingReason(
            String pluginReason,
            Map<String, Object> modelFamilyReasons) {
        if (!pluginReason.isBlank()) {
            return pluginReason;
        }
        if (modelFamilyReasons != null) {
            for (Object reason : modelFamilyReasons.values()) {
                String text = FeatureSupport.stringValue(reason);
                if (!text.isBlank()) {
                    return text;
                }
            }
        }
        return "";
    }

    public static String normalizeTokenizerMetadataStatusToken(String status) {
        String normalized = FeatureScaffoldService.normalizeFeatureId(status);
        return switch (normalized) {
            case "ready", "pending" -> normalized;
            default -> "";
        };
    }


    public static ServiceEntry readServiceEntry(JarFile jar, String entryName) throws java.io.IOException {
        var entry = jar.getEntry(entryName);
        if (entry == null) {
            return new ServiceEntry(false, List.of());
        }
        try (var input = jar.getInputStream(entry)) {
            String serviceText = new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            List<String> providers = serviceText.lines()
                    .map(String::trim)
                    .filter(line -> !line.isEmpty())
                    .filter(line -> !line.startsWith("#"))
                    .toList();
            return new ServiceEntry(true, providers);
        }
    }

    public static ManifestEntry readManifestEntry(JarFile jar) {
        ManifestEntry preferred = readManifestEntry(jar, FeatureConstants.MANIFEST_ENTRY);
        if (preferred.hasEntry()) {
            return preferred;
        }
        return readManifestEntry(jar, FeatureConstants.LEGACY_MANIFEST_ENTRY);
    }

    public static ManifestEntry readManifestEntry(JarFile jar, String entryName) {
        var entry = jar.getEntry(entryName);
        if (entry == null) {
            return new ManifestEntry(Map.of(), "", null);
        }
        try (var input = jar.getInputStream(entry)) {
            @SuppressWarnings("unchecked")
            Map<String, Object> manifest = new ObjectMapper().readValue(input, Map.class);
            return new ManifestEntry(manifest == null ? Map.of() : manifest, entryName, null);
        } catch (Exception e) {
            return new ManifestEntry(Map.of(), entryName, e.getMessage());
        }
    }

    public static Map<String, Boolean> classPresence(
            JarFile jar,
            List<String> providers,
            List<String> adapterProviders,
            List<String> modelFamilyProviders,
            List<String> aqliPluginProviders,
            Map<String, Object> manifest,
            Map<String, Object> pluginDescriptor) {
        Set<String> declared = new LinkedHashSet<>();
        if (providers != null) {
            declared.addAll(providers);
        }
        if (adapterProviders != null) {
            declared.addAll(adapterProviders);
        }
        if (modelFamilyProviders != null) {
            declared.addAll(modelFamilyProviders);
        }
        if (aqliPluginProviders != null) {
            declared.addAll(aqliPluginProviders);
        }
        declared.addAll(manifestCapabilityClasses(manifest));
        String pluginMainClass = manifestValue(pluginDescriptor, "mainClass");
        if (!pluginMainClass.isBlank()) {
            declared.add(pluginMainClass);
        }
        if (declared.isEmpty()) {
            return Map.of();
        }
        Set<String> classes = new LinkedHashSet<>();
        jar.stream()
                .map(entry -> entry == null ? "" : entry.getName())
                .filter(name -> name.endsWith(".class"))
                .map(FeatureManifestSupport::classNameFromEntry)
                .forEach(classes::add);
        Map<String, Boolean> result = new LinkedHashMap<>();
        for (String className : declared) {
            if (className != null && !className.isBlank()) {
                result.put(className, classes.contains(className));
            }
        }
        return Map.copyOf(result);
    }

    public static String classNameFromEntry(String entryName) {
        String withoutSuffix = entryName.substring(0, entryName.length() - ".class".length());
        return withoutSuffix.replace('/', '.').replace('\\', '.');
    }


    public static String manifestSummary(Map<String, Object> manifest) {
        String id = manifestValue(manifest, "id");
        String name = manifestValue(manifest, "name");
        String version = manifestValue(manifest, "version");
        List<String> parts = new ArrayList<>();
        if (!id.isBlank()) {
            parts.add(id);
        }
        if (!name.isBlank()) {
            parts.add("(" + name + ")");
        }
        if (!version.isBlank()) {
            parts.add("v" + version);
        }
        return parts.isEmpty() ? "present" : String.join(" ", parts);
    }


    public static String manifestCapabilitiesSummary(Map<String, Object> manifest) {
        List<String> parts = new ArrayList<>();
        for (Map<String, Object> capability : manifestCapabilities(manifest)) {
            String id = manifestValue(capability, "id");
            String kind = manifestCapabilityKind(capability);
            if (!id.isBlank()) {
                parts.add(kind + ":" + id);
            } else {
                parts.add(kind);
            }
        }
        return String.join(", ", parts);
    }

    public static String manifestValue(Map<String, Object> manifest, String key) {
        Object value = manifest == null ? null : manifest.get(key);
        return value == null ? "" : String.valueOf(value).trim();
    }

    public static void putManifestValue(Map<String, Object> target, Map<String, Object> source, String key) {
        Object value = source == null ? null : source.get(key);
        if (value != null && !String.valueOf(value).isBlank()) {
            target.put(key, value);
        }
    }

    public static List<Map<String, Object>> manifestPipelines(Map<String, Object> manifest) {
        return manifestObjectList(manifest, "pipelines");
    }

    public static List<Map<String, Object>> manifestModelFamilies(Map<String, Object> manifest) {
        return manifestObjectList(manifest, "model_families");
    }

    public static List<Map<String, Object>> manifestCapabilities(Map<String, Object> manifest) {
        if (manifest == null || manifest.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> capabilities = new ArrayList<>();
        for (Map<String, Object> pipeline : manifestObjectList(manifest, "pipelines")) {
            Map<String, Object> capability = new LinkedHashMap<>(pipeline);
            capability.putIfAbsent("kind", FeaturesCommand.FeatureAdapterKinds.PIPELINE);
            capability.put("_manifest_source", "pipelines");
            capabilities.add(capability);
        }
        for (Map<String, Object> family : manifestModelFamilies(manifest)) {
            Map<String, Object> item = new LinkedHashMap<>(family);
            item.putIfAbsent("kind", FeatureConstants.MODEL_FAMILY_KIND);
            item.put("_manifest_source", "model_families");
            capabilities.add(item);
        }
        for (Map<String, Object> capability : manifestObjectList(manifest, "capabilities")) {
            Map<String, Object> item = new LinkedHashMap<>(capability);
            item.putIfAbsent("kind", FeaturesCommand.FeatureAdapterKinds.CAPABILITY);
            item.put("_manifest_source", "capabilities");
            capabilities.add(item);
        }
        for (Map<String, Object> adapter : manifestObjectList(manifest, "adapters")) {
            Map<String, Object> item = new LinkedHashMap<>(adapter);
            item.putIfAbsent("kind", FeaturesCommand.FeatureAdapterKinds.ADAPTER);
            item.put("_manifest_source", "adapters");
            capabilities.add(item);
        }

        Set<String> seen = new LinkedHashSet<>();
        List<Map<String, Object>> deduped = new ArrayList<>();
        for (Map<String, Object> capability : capabilities) {
            String key = manifestCapabilityKind(capability) + "|"
                    + manifestValue(capability, "id") + "|"
                    + manifestValue(capability, "class") + "|"
                    + manifestValue(capability, "provider");
            if (seen.add(key)) {
                deduped.add(capability);
            }
        }
        return List.copyOf(deduped);
    }

    public static List<Map<String, Object>> manifestObjectList(Map<String, Object> manifest, String key) {
        Object value = manifest == null ? null : manifest.get(key);
        if (!(value instanceof List<?> rawItems)) {
            return List.of();
        }
        List<Map<String, Object>> items = new ArrayList<>();
        for (Object rawItem : rawItems) {
            if (rawItem instanceof Map<?, ?> rawMap) {
                Map<String, Object> item = new LinkedHashMap<>();
                rawMap.forEach((rawKey, rawValue) -> {
                    if (rawKey != null) {
                        item.put(String.valueOf(rawKey), rawValue);
                    }
                });
                items.add(item);
            }
        }
        return List.copyOf(items);
    }

    public static String manifestCapabilityKind(Map<String, Object> capability) {
        String kind = FeatureSupport.firstNonBlank(
                manifestValue(capability, "kind"),
                manifestValue(capability, "type"),
                manifestValue(capability, "domain"));
        String source = manifestValue(capability, "_manifest_source");
        if (kind.isBlank() && "pipelines".equals(source)) {
            kind = FeaturesCommand.FeatureAdapterKinds.PIPELINE;
        } else if (kind.isBlank() && "model_families".equals(source)) {
            kind = FeatureConstants.MODEL_FAMILY_KIND;
        } else if (kind.isBlank() && "adapters".equals(source)) {
            kind = FeaturesCommand.FeatureAdapterKinds.ADAPTER;
        }
        return FeaturesCommand.FeatureAdapterKinds.normalize(kind);
    }

    public static List<String> manifestStringList(Object value) {
        if (value == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        if (value instanceof Iterable<?> items) {
            for (Object item : items) {
                if (item != null && !String.valueOf(item).isBlank()) {
                    result.add(String.valueOf(item).trim());
                }
            }
        } else if (value instanceof String text) {
            for (String item : text.split(",")) {
                if (!item.isBlank()) {
                    result.add(item.trim());
                }
            }
        } else if (!String.valueOf(value).isBlank()) {
            result.add(String.valueOf(value).trim());
        }
        return List.copyOf(result);
    }


    public static List<String> manifestPipelineIds(Map<String, Object> manifest) {
        List<String> ids = new ArrayList<>();
        for (Map<String, Object> pipeline : manifestPipelines(manifest)) {
            Object id = pipeline.get("id");
            if (id != null && !String.valueOf(id).isBlank()) {
                ids.add(String.valueOf(id).trim());
            }
        }
        return ids;
    }

    public static List<String> manifestPipelineClasses(Map<String, Object> manifest) {
        List<String> classes = new ArrayList<>();
        for (Map<String, Object> pipeline : manifestPipelines(manifest)) {
            Object className = pipeline.get("class");
            if (className != null && !String.valueOf(className).isBlank()) {
                classes.add(String.valueOf(className).trim());
            }
        }
        return classes;
    }

    public static List<String> manifestModelFamilyClasses(Map<String, Object> manifest) {
        List<String> classes = new ArrayList<>();
        for (Map<String, Object> family : manifestModelFamilies(manifest)) {
            Object className = family.get("class");
            if (className != null && !String.valueOf(className).isBlank()) {
                classes.add(String.valueOf(className).trim());
            }
        }
        return classes;
    }

    public static List<String> manifestModelFamilyIds(Map<String, Object> manifest) {
        List<String> ids = new ArrayList<>();
        for (Map<String, Object> family : manifestModelFamilies(manifest)) {
            Object id = family.get("id");
            if (id != null && !String.valueOf(id).isBlank()) {
                ids.add(String.valueOf(id).trim());
            }
        }
        return List.copyOf(new ArrayList<>(new LinkedHashSet<>(ids)));
    }

    public static List<String> manifestCapabilityIds(Map<String, Object> manifest) {
        List<String> ids = new ArrayList<>();
        for (Map<String, Object> capability : manifestCapabilities(manifest)) {
            Object id = capability.get("id");
            if (id != null && !String.valueOf(id).isBlank()) {
                ids.add(String.valueOf(id).trim());
            }
        }
        return List.copyOf(new ArrayList<>(new LinkedHashSet<>(ids)));
    }

    public static List<String> manifestCapabilityClasses(Map<String, Object> manifest) {
        List<String> classes = new ArrayList<>();
        for (Map<String, Object> capability : manifestCapabilities(manifest)) {
            Object className = capability.get("class");
            if (className != null && !String.valueOf(className).isBlank()) {
                classes.add(String.valueOf(className).trim());
            }
        }
        return List.copyOf(new ArrayList<>(new LinkedHashSet<>(classes)));
    }

    public static List<String> manifestCapabilityKinds(Map<String, Object> manifest) {
        List<String> kinds = new ArrayList<>();
        for (Map<String, Object> capability : manifestCapabilities(manifest)) {
            kinds.add(manifestCapabilityKind(capability));
        }
        return List.copyOf(new ArrayList<>(new LinkedHashSet<>(kinds)));
    }

}
