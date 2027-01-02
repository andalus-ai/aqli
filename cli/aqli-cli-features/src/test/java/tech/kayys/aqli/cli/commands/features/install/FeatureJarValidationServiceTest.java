package tech.kayys.aqli.cli.commands.features.install;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class FeatureJarValidationServiceTest {

    @Test
    void reportsMissingServiceEntryAndManifestForEmptyJar() {
        FeatureJarValidationService.Result result = validate(input(
                null, false, List.of(), false, List.of(), false, List.of(),
                false, List.of(), null, null, null, null, Map.of(), List.of(), false));

        assertFalse(result.valid());
        assertTrue(result.errors().stream().anyMatch(message -> message.contains("has no META-INF/services")));
        assertTrue(result.warnings().stream().anyMatch(message -> message.contains("has no META-INF/aqli-extension.json")));
    }

    @Test
    void reportsPipelineManifestWithoutPipelineServiceEntry() {
        Map<String, Object> manifest = Map.of(
                "id", "org.example.pipeline",
                "name", "Example Pipeline",
                "version", "1.0.0",
                "pipelines", List.of(Map.of("id", "text", "class", "org.example.TextPipeline")));

        FeatureJarValidationService.Result result = validate(input(
                null, false, List.of(), false, List.of(), false, List.of(),
                false, List.of(), null, null, manifest, null,
                Map.of("org.example.TextPipeline", true), List.of(), false));

        assertTrue(result.errors().stream().anyMatch(message -> message.contains("declares pipelines")));
    }

    @Test
    void promotesWarningsToErrorsInStrictMode() {
        Map<String, Object> manifest = Map.of(
                "id", "org.example.family",
                "name", "Example Family",
                "version", "1.0.0",
                "model_families", List.of(Map.of("id", "example", "class", "org.example.ModelFamily")));
        FeatureJarValidationService.Result lenient = validate(input(
                null, false, List.of(), false, List.of(), false, List.of(),
                false, List.of(), null, null, manifest, null,
                Map.of("org.example.ModelFamily", true), List.of(), false));
        FeatureJarValidationService.Result strict = validate(input(
                null, false, List.of(), false, List.of(), false, List.of(),
                false, List.of(), null, null, manifest, null,
                Map.of("org.example.ModelFamily", true), List.of(), true));

        assertFalse(lenient.warnings().isEmpty());
        assertTrue(strict.errors().containsAll(strict.warnings()));
        assertTrue(strict.errors().size() >= lenient.errors().size());
    }

    @Test
    void reportsModelFamilyPluginReadinessWarnings() {
        Map<String, Object> manifest = Map.of(
                "id", "org.example.family",
                "name", "Example Family",
                "version", "1.0.0",
                "model_families", List.of(Map.of("id", "example", "class", "org.example.ModelFamily")));

        FeatureJarValidationService.Result result = validate(input(
                null, false, List.of(), false, List.of(), false, List.of(),
                false, List.of(), null, null, manifest, null,
                Map.of("org.example.ModelFamily", true), List.of(), false));

        assertTrue(result.warnings().stream().anyMatch(message -> message.contains("no META-INF/services/tech.kayys.aqli.spi.plugin.AqliPlugin")));
        assertTrue(result.warnings().stream().anyMatch(message -> message.contains("no plugin.json")));
    }

    private static FeatureJarValidationService.Result validate(FeatureJarValidationService.Input input) {
        return FeatureJarValidationService.validate(input);
    }

    private static FeatureJarValidationService.Input input(
            String jarError,
            boolean hasPipelineService,
            List<String> pipelineProviders,
            boolean hasAdapterService,
            List<String> adapterProviders,
            boolean hasModelFamilyService,
            List<String> modelFamilyProviders,
            boolean hasPluginService,
            List<String> pluginProviders,
            Map<String, Object> pluginDescriptor,
            String pluginDescriptorError,
            Map<String, Object> manifest,
            String manifestError,
            Map<String, Boolean> classPresence,
            List<String> lockWarnings,
            boolean strict) {
        return new FeatureJarValidationService.Input(
                jarError, hasPipelineService, pipelineProviders,
                hasAdapterService, adapterProviders,
                hasModelFamilyService, modelFamilyProviders,
                hasPluginService, pluginProviders,
                pluginDescriptor, pluginDescriptorError,
                manifest, manifestError, classPresence, lockWarnings,
                "1.0.0", "25", strict);
    }
}
