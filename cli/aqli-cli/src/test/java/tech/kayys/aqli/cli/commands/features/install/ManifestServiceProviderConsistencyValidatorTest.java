package tech.kayys.aqli.cli.commands.features.install;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class ManifestServiceProviderConsistencyValidatorTest {

    @Test
    void returnsNoWarningsWhenManifestAndServiceProvidersMatch() {
        Map<String, Object> manifest = Map.of(
                "pipelines", List.of(Map.of("id", "text", "class", "example.TextPipeline")),
                "capabilities", List.of(Map.of("id", "audio", "class", "example.AudioAdapter")),
                "model_families", List.of(Map.of("id", "family", "class", "example.ModelFamily")));

        assertTrue(validate(manifest,
                List.of("example.TextPipeline"),
                List.of("example.AudioAdapter"), true,
                List.of("example.ModelFamily"),
                List.of("example.ModelFamily"),
                true,
                Map.of("mainClass", "example.ModelFamily")).warnings().isEmpty());
    }

    @Test
    void reportsPipelineProviderAndManifestMismatches() {
        Map<String, Object> manifest = Map.of(
                "pipelines", List.of(Map.of("class", "example.ManifestPipeline")));

        List<String> warnings = validate(manifest,
                List.of("example.ServicePipeline"), List.of(), false, List.of(), List.of(), false, Map.of()).warnings();

        assertEquals(2, warnings.size());
        assertTrue(warnings.get(0).contains("Service provider is not listed"));
        assertTrue(warnings.get(1).contains("Manifest pipeline class is not listed"));
    }

    @Test
    void checksAdapterProvidersOnlyWhenManifestDeclaresCapabilityClasses() {
        Map<String, Object> manifest = Map.of(
                "adapters", List.of(Map.of("class", "example.ManifestAdapter")));

        List<String> warnings = validate(manifest,
                List.of(), List.of("example.ServiceAdapter"), true, List.of(), List.of(), false, Map.of()).warnings();

        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("Adapter service provider"));
    }


    @Test
    void ignoresAdapterProvidersWhenServiceEntryIsAbsent() {
        Map<String, Object> manifest = Map.of(
                "adapters", List.of(Map.of("class", "example.ManifestAdapter")));

        assertTrue(validate(manifest,
                List.of(), List.of("example.ServiceAdapter"), false, List.of(), List.of(), false, Map.of())
                .warnings().isEmpty());
    }

    @Test
    void validatesModelFamilyAndPluginProviderConsistency() {
        Map<String, Object> manifest = Map.of(
                "model_families", List.of(Map.of("class", "example.ManifestFamily")));

        List<String> warnings = validate(manifest,
                List.of(),
                List.of(),
                false,
                List.of("example.ServiceFamily"),
                List.of("example.OtherPlugin"),
                true,
                Map.of("mainClass", "example.OtherMain")).warnings();

        assertEquals(5, warnings.size());
        assertTrue(warnings.get(0).contains("Model-family service provider"));
        assertTrue(warnings.get(1).contains("Manifest model-family class"));
        assertTrue(warnings.get(2).contains("AqliPlugin service provider"));
        assertTrue(warnings.get(3).contains("Manifest model-family class is not listed in AqliPlugin service providers"));
        assertTrue(warnings.get(4).contains("Plugin descriptor mainClass"));
    }

    @Test
    void ignoresMissingManifestOrManifestsWithoutCapabilities() {
        assertTrue(validate(null, List.of(), List.of(), false, List.of(), List.of(), false, Map.of())
                .warnings().isEmpty());
        assertTrue(validate(Map.of("id", "empty"), List.of(), List.of(), false, List.of(), List.of(), false, Map.of())
                .warnings().isEmpty());
    }

    private static ManifestServiceProviderConsistencyValidator.Result validate(
            Map<String, Object> manifest,
            List<String> pipelines,
            List<String> adapters,
            boolean hasAdapterService,
            List<String> modelFamilies,
            List<String> plugins,
            boolean hasPluginService,
            Map<String, Object> descriptor) {
        return ManifestServiceProviderConsistencyValidator.validate(
                manifest, pipelines, adapters, hasAdapterService, modelFamilies, plugins, hasPluginService, descriptor);
    }
}
