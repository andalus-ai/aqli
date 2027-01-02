package tech.kayys.aqli.cli.commands.features.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class FeatureManifestDiscoveryTest {

    @Test
    void mapsManifestCapabilityToScannedFeature() {
        Map<String, Object> manifest = Map.of(
                "id", "org.example.extension",
                "name", "Example Extension",
                "version", "1.2.3");
        Map<String, Object> capability = Map.ofEntries(
                Map.entry("id", "text-generation"),
                Map.entry("kind", "pipeline"),
                Map.entry("name", "Text Generation"),
                Map.entry("family", "chat"),
                Map.entry("class", "org.example.TextPipeline"),
                Map.entry("_manifest_source", "pipelines"),
                Map.entry("inputs", List.of("text")),
                Map.entry("outputs", List.of("text")),
                Map.entry("tags", List.of("chat", "local")),
                Map.entry("provider", "example"),
                Map.entry("formats", List.of("gguf")));

        List<FeatureManifestDiscovery.DiscoveredFeature> result = FeatureManifestDiscovery.discover(
                "/extensions/example.jar", "warning", manifest, List.of(capability));

        assertEquals(1, result.size());
        FeatureManifestDiscovery.DiscoveredFeature feature = result.getFirst();
        assertEquals("text-generation", feature.id());
        assertEquals("Text Generation", feature.name());
        assertEquals("1.2.3", feature.version());
        assertEquals("pipeline", feature.kind());
        assertEquals("chat", feature.family());
        assertEquals(List.of("text"), feature.inputs());
        assertEquals(List.of("text"), feature.outputs());
        assertEquals(List.of("chat", "local"), feature.tags());
        assertEquals("scan-warning", feature.source());
        assertEquals("org.example.TextPipeline", feature.className());
        assertEquals("/extensions/example.jar", feature.codeSource());
        assertEquals("org.example.extension", feature.metadata().get("feature_id"));
        assertEquals(List.of("gguf"), feature.metadata().get("formats"));
    }

    @Test
    void fallsBackToExtensionIdAndSkipsCapabilitiesWithoutAnyId() {
        Map<String, Object> manifest = Map.of("id", "org.example.extension", "version", "1.0.0");
        List<Map<String, Object>> capabilities = List.of(
                Map.of("kind", "adapter", "name", "Fallback"),
                Map.of("kind", "adapter", "name", "No identifier"));
        List<FeatureManifestDiscovery.DiscoveredFeature> result = FeatureManifestDiscovery.discover(
                "example.jar", "ok", manifest, capabilities);

        assertEquals(2, result.size());
        assertEquals("org.example.extension", result.get(0).id());
        assertEquals("Fallback", result.get(0).name());
        assertEquals("org.example.extension", result.get(1).id());
    }

    @Test
    void returnsEmptyForMissingManifestOrCapabilities() {
        assertTrue(FeatureManifestDiscovery.discover("x.jar", "ok", Map.of(), List.of()).isEmpty());
        assertTrue(FeatureManifestDiscovery.discover("x.jar", "ok", Map.of("id", "x"), List.of()).isEmpty());
    }
}
