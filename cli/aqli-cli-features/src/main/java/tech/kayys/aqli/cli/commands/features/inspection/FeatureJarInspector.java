package tech.kayys.aqli.cli.commands.features.inspection;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.jar.JarFile;

/** Reads extension/plugin metadata directly from a JAR without applying install policy. */
public final class FeatureJarInspector {
    private static final String PIPELINE_SERVICE = "META-INF/services/tech.kayys.aqli.spi.pipeline.ModelPipeline";
    private static final String ADAPTER_SERVICE = "META-INF/services/tech.kayys.aqli.spi.feature.FeatureAdapter";
    private static final String MODEL_FAMILY_SERVICE = "META-INF/services/tech.kayys.aljabr.spi.model.ModelFamilyPlugin";
    private static final String AQLI_PLUGIN_SERVICE = "META-INF/services/tech.kayys.aqli.spi.plugin.AqliPlugin";
    private static final String MANIFEST_ENTRY = "META-INF/aqli-extension.json";
    private static final String LEGACY_MANIFEST_ENTRY = "META-INF/aqli-feature.json";
    private static final String PLUGIN_DESCRIPTOR_ENTRY = "plugin.json";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private FeatureJarInspector() {
    }

    public static Inspection inspect(Path jarPath) {
        try (JarFile jar = new JarFile(jarPath.toFile())) {
            ServiceEntry pipelines = readServiceEntry(jar, PIPELINE_SERVICE);
            ServiceEntry adapters = readServiceEntry(jar, ADAPTER_SERVICE);
            ServiceEntry families = readServiceEntry(jar, MODEL_FAMILY_SERVICE);
            ServiceEntry plugins = readServiceEntry(jar, AQLI_PLUGIN_SERVICE);
            ManifestEntry manifest = readManifestEntry(jar);
            ManifestEntry plugin = readManifestEntry(jar, PLUGIN_DESCRIPTOR_ENTRY);
            Map<String, Boolean> presence = classPresence(
                    jar, pipelines.providers(), adapters.providers(), families.providers(),
                    plugins.providers(), manifest.manifest(), plugin.manifest());
            return new Inspection(jarPath.toString(),
                    pipelines.present(), pipelines.providers(),
                    adapters.present(), adapters.providers(),
                    families.present(), families.providers(),
                    plugins.present(), plugins.providers(),
                    plugin.manifest(), plugin.entryName(), plugin.error(),
                    manifest.manifest(), manifest.entryName(), manifest.error(), presence, null);
        } catch (Exception e) {
            return new Inspection(jarPath.toString(), false, List.of(), false, List.of(),
                    false, List.of(), false, List.of(), Map.of(), "", null,
                    Map.of(), "", null, Map.of(), e.getMessage());
        }
    }

    private static ServiceEntry readServiceEntry(JarFile jar, String name) throws IOException {
        var entry = jar.getEntry(name);
        if (entry == null) return new ServiceEntry(false, List.of());
        try (var input = jar.getInputStream(entry)) {
            String text = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            List<String> providers = text.lines().map(String::trim)
                    .filter(line -> !line.isEmpty()).filter(line -> !line.startsWith("#")).toList();
            return new ServiceEntry(true, providers);
        }
    }

    private static ManifestEntry readManifestEntry(JarFile jar) {
        ManifestEntry preferred = readManifestEntry(jar, MANIFEST_ENTRY);
        return preferred.hasEntry() ? preferred : readManifestEntry(jar, LEGACY_MANIFEST_ENTRY);
    }

    private static ManifestEntry readManifestEntry(JarFile jar, String name) {
        var entry = jar.getEntry(name);
        if (entry == null) return new ManifestEntry(Map.of(), "", null);
        try (var input = jar.getInputStream(entry)) {
            @SuppressWarnings("unchecked")
            Map<String, Object> value = MAPPER.readValue(input, Map.class);
            return new ManifestEntry(value == null ? Map.of() : value, name, null);
        } catch (Exception e) {
            return new ManifestEntry(Map.of(), name, e.getMessage());
        }
    }

    private static Map<String, Boolean> classPresence(
            JarFile jar, List<String> providers, List<String> adapterProviders,
            List<String> familyProviders, List<String> pluginProviders,
            Map<String, Object> manifest, Map<String, Object> pluginDescriptor) {
        Set<String> declared = new LinkedHashSet<>();
        declared.addAll(providers);
        declared.addAll(adapterProviders);
        declared.addAll(familyProviders);
        declared.addAll(pluginProviders);
        declared.addAll(manifestCapabilityClasses(manifest));
        Object mainClass = pluginDescriptor.get("mainClass");
        if (mainClass != null && !String.valueOf(mainClass).isBlank()) {
            declared.add(String.valueOf(mainClass).trim());
        }
        if (declared.isEmpty()) return Map.of();

        Set<String> archiveClasses = new LinkedHashSet<>();
        jar.stream().map(entry -> entry == null ? "" : entry.getName())
                .filter(name -> name.endsWith(".class"))
                .map(FeatureJarInspector::classNameFromEntry).forEach(archiveClasses::add);
        Map<String, Boolean> result = new LinkedHashMap<>();
        for (String name : declared) {
            if (name != null && !name.isBlank()) result.put(name, archiveClasses.contains(name));
        }
        return Map.copyOf(result);
    }

    private static List<String> manifestCapabilityClasses(Map<String, Object> manifest) {
        Set<String> classes = new LinkedHashSet<>();
        for (String key : List.of("pipelines", "model_families", "capabilities", "adapters")) {
            Object raw = manifest.get(key);
            if (!(raw instanceof List<?> items)) continue;
            for (Object item : items) {
                if (item instanceof Map<?, ?> values) {
                    Object name = values.get("class");
                    if (name != null && !String.valueOf(name).isBlank()) classes.add(String.valueOf(name).trim());
                }
            }
        }
        return List.copyOf(classes);
    }

    private static String classNameFromEntry(String name) {
        return name.substring(0, name.length() - ".class".length()).replace('/', '.').replace('\\', '.');
    }

    public record Inspection(
            String path, boolean hasServiceEntry, List<String> providers,
            boolean hasAdapterServiceEntry, List<String> adapterProviders,
            boolean hasModelFamilyServiceEntry, List<String> modelFamilyProviders,
            boolean hasAqliPluginServiceEntry, List<String> aqliPluginProviders,
            Map<String, Object> pluginDescriptor, String pluginDescriptorEntryName, String pluginDescriptorError,
            Map<String, Object> manifest, String manifestEntryName, String manifestError,
            Map<String, Boolean> classPresence, String error) {
        public Inspection {
            providers = immutable(providers);
            adapterProviders = immutable(adapterProviders);
            modelFamilyProviders = immutable(modelFamilyProviders);
            aqliPluginProviders = immutable(aqliPluginProviders);
            pluginDescriptor = immutableMap(pluginDescriptor);
            manifest = immutableMap(manifest);
            classPresence = classPresence == null ? Map.of() : Map.copyOf(classPresence);
        }
        private static List<String> immutable(List<String> values) {
            return values == null ? List.of() : List.copyOf(values);
        }
        private static Map<String, Object> immutableMap(Map<String, Object> values) {
            return values == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(values));
        }
    }

    private record ServiceEntry(boolean present, List<String> providers) {
    }
    private record ManifestEntry(Map<String, Object> manifest, String entryName, String error) {
        boolean hasEntry() {
            return (entryName != null && !entryName.isBlank())
                    || (error != null && !error.isBlank())
                    || (manifest != null && !manifest.isEmpty());
        }
    }
}
