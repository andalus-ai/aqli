package tech.kayys.aqli.cli.commands.features.install;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class FeaturePackageJarConsistencyValidatorTest {

    @Test
    void returnsNoWarningsWhenPackageAndJarMetadataMatch() {
        Map<String, Object> packageManifest = manifest("org.example", "Example", "1.2.0",
                Map.of("java", "25"), "META-INF/aqli/extension.json");
        Map<String, Object> jarManifest = manifest("org.example", "Example", "1.2.0",
                Map.of("java", "25"), null);

        assertTrue(FeaturePackageJarConsistencyValidator.validate(
                packageManifest, jarManifest, "META-INF/aqli/extension.json").isEmpty());
    }

    @Test
    void reportsIdentityAndVersionMismatches() {
        Map<String, Object> packageManifest = manifest("package.id", "Package", "1.0",
                Map.of(), null);
        Map<String, Object> jarManifest = manifest("jar.id", "Jar", "2.0",
                Map.of(), null);

        List<String> warnings = FeaturePackageJarConsistencyValidator.validate(
                packageManifest, jarManifest, "META-INF/aqli/extension.json");

        assertEquals(3, warnings.size());
        assertTrue(warnings.get(0).contains("package.id"));
        assertTrue(warnings.get(1).contains("Package"));
        assertTrue(warnings.get(2).contains("2.0"));
    }

    @Test
    void reportsMissingAndMismatchedRequiredDependencies() {
        Map<String, Object> packageManifest = manifest("id", "name", "1",
                Map.of("java", "25", "aqli", ">=2"), null);
        Map<String, Object> jarManifest = manifest("id", "name", "1",
                Map.of("java", "21"), null);

        List<String> warnings = FeaturePackageJarConsistencyValidator.validate(
                packageManifest, jarManifest, "META-INF/aqli/extension.json");

        assertEquals(2, warnings.size());
        assertTrue(warnings.stream().anyMatch(warning -> warning.contains("requires.java")));
        assertTrue(warnings.stream().anyMatch(warning -> warning.contains("requires.aqli")));
    }

    @Test
    void reportsDeclaredJarManifestEntryMismatch() {
        Map<String, Object> packageManifest = manifest("id", "name", "1",
                Map.of(), "META-INF/aqli/other.json");
        Map<String, Object> jarManifest = manifest("id", "name", "1", Map.of(), null);

        List<String> warnings = FeaturePackageJarConsistencyValidator.validate(
                packageManifest, jarManifest, "META-INF/aqli/extension.json");

        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("other.json"));
    }

    @Test
    void ignoresAbsentPackageOrJarManifest() {
        assertTrue(FeaturePackageJarConsistencyValidator.validate(
                null, Map.of("id", "jar"), "manifest.json").isEmpty());
        assertTrue(FeaturePackageJarConsistencyValidator.validate(
                Map.of("id", "package"), null, "manifest.json").isEmpty());
    }

    private static Map<String, Object> manifest(
            String id, String name, String version, Map<String, String> requires, String artifactManifest) {
        Map<String, Object> manifest = new LinkedHashMap<>();
        manifest.put("id", id);
        manifest.put("name", name);
        manifest.put("version", version);
        manifest.put("requires", requires);
        if (artifactManifest != null) {
            manifest.put("artifacts", List.of(Map.of(
                    "type", "java-jar",
                    "path", "lib/example.jar",
                    "manifest", artifactManifest)));
        }
        return manifest;
    }
}
