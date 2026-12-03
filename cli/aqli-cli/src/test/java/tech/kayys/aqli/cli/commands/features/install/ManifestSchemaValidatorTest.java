package tech.kayys.aqli.cli.commands.features.install;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

class ManifestSchemaValidatorTest {
    private static final Set<String> MODALITIES = Set.of("TEXT", "IMAGE", "AUDIO", "VIDEO", "STRUCTURED");

    @Test
    void reportsMissingTopLevelMetadataAndCapabilities() {
        ManifestSchemaValidator.Result result = ManifestSchemaValidator.validate(Map.of(), Map.of(), MODALITIES);

        assertTrue(result.warnings().contains("Extension manifest is missing 'id'"));
        assertTrue(result.warnings().contains("Extension manifest is missing 'name'"));
        assertTrue(result.warnings().contains("Extension manifest is missing 'version'"));
        assertTrue(result.warnings().contains(
                "Extension manifest has no pipelines, model_families, capabilities, or adapters"));
        assertTrue(result.errors().isEmpty());
    }

    @Test
    void validatesPipelineIdentityClassAndModalities() {
        Map<String, Object> pipeline = Map.of(
                "id", "Invalid ID",
                "class", "bad..Pipeline",
                "inputs", List.of("text", "telepathy"),
                "outputs", List.of("image"));
        ManifestSchemaValidator.Result result = ManifestSchemaValidator.validate(
                Map.of("id", "Bad ID", "name", "Example", "version", "1", "pipelines", List.of(pipeline)),
                Map.of(),
                MODALITIES);

        assertTrue(result.warnings().stream().anyMatch(w -> w.contains("manifest id should use lowercase")));
        assertTrue(result.warnings().stream().anyMatch(w -> w.contains("id should use lowercase")));
        assertTrue(result.warnings().stream().anyMatch(w -> w.contains("not a valid Java class name")));
        assertTrue(result.warnings().stream().anyMatch(w -> w.contains("unknown inputs modality: telepathy")));
        assertTrue(result.warnings().stream().noneMatch(w -> w.contains("unknown inputs modality: text")));
    }

    @Test
    void reportsMissingClassesAndRequiredPipelineClass() {
        Map<String, Object> pipeline = Map.of(
                "id", "text-generation",
                "class", "org.example.Missing",
                "inputs", List.of("TEXT"),
                "outputs", List.of("TEXT"));
        ManifestSchemaValidator.Result result = ManifestSchemaValidator.validate(
                Map.of("id", "sample", "name", "Sample", "version", "1", "pipelines", List.of(pipeline)),
                Map.of("org.example.Missing", false),
                MODALITIES);

        assertTrue(result.warnings().stream().anyMatch(w -> w.contains("class not found in jar")));
    }

    @Test
    void detectsDuplicateCapabilityIdsWithinTheirKind() {
        Map<String, Object> first = Map.of(
                "id", "same",
                "class", "org.example.First",
                "inputs", List.of("TEXT"),
                "outputs", List.of("TEXT"));
        Map<String, Object> second = Map.of(
                "id", "same",
                "class", "org.example.Second",
                "inputs", List.of("TEXT"),
                "outputs", List.of("TEXT"));
        ManifestSchemaValidator.Result result = ManifestSchemaValidator.validate(
                Map.of("id", "sample", "name", "Sample", "version", "1", "pipelines", List.of(first, second)),
                Map.of(),
                MODALITIES);

        assertEquals(1, result.warnings().stream()
                .filter(w -> w.equals("Extension manifest capability id is duplicated for kind: pipeline:same"))
                .count());
    }

    @Test
    void acceptsNonPipelineCapabilitiesWithoutPipelineModalities() {
        Map<String, Object> capability = Map.of("id", "vision", "kind", "capability");
        ManifestSchemaValidator.Result result = ManifestSchemaValidator.validate(
                Map.of("id", "sample", "name", "Sample", "version", "1", "capabilities", List.of(capability)),
                Map.of(),
                MODALITIES);

        assertTrue(result.warnings().stream().noneMatch(w -> w.contains("modalities")));
    }
}
