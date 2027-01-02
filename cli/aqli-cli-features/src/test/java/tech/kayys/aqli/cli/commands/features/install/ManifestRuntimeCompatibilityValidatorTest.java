package tech.kayys.aqli.cli.commands.features.install;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

class ManifestRuntimeCompatibilityValidatorTest {
    private static final ManifestRuntimeCompatibilityValidator.RuntimeContext RUNTIME =
            new ManifestRuntimeCompatibilityValidator.RuntimeContext("1.4.2", "25.0.1");

    @Test
    void warnsWhenRequiresMetadataIsMissing() {
        var result = ManifestRuntimeCompatibilityValidator.validate(Map.of(), RUNTIME);

        assertEquals(1, result.warnings().size());
        assertEquals("Extension manifest has no 'requires' compatibility metadata", result.warnings().get(0));
        assertTrue(result.errors().isEmpty());
    }

    @Test
    void warnsWhenRequiresIsNotAnObject() {
        var result = ManifestRuntimeCompatibilityValidator.validate(Map.of("requires", ">=1.0"), RUNTIME);

        assertEquals("Extension manifest 'requires' should be an object", result.warnings().get(0));
        assertTrue(result.errors().isEmpty());
    }

    @Test
    void acceptsSupportedRuntimeAndJavaConstraints() {
        var result = ManifestRuntimeCompatibilityValidator.validate(
                Map.of("requires", Map.of("aqli_runtime", ">=1.2.0,<2.0.0", "java", "25.x")),
                RUNTIME);

        assertTrue(result.warnings().isEmpty());
        assertTrue(result.errors().isEmpty());
    }

    @Test
    void reportsIncompatibleRuntimeAndJavaConstraintsAsErrors() {
        var result = ManifestRuntimeCompatibilityValidator.validate(
                Map.of("requires", Map.of("aqli", ">=2.0.0", "java", "<21")),
                RUNTIME);

        assertEquals(2, result.errors().size());
        assertTrue(result.errors().get(0).contains("requires aqli >=2.0.0"));
        assertTrue(result.errors().get(1).contains("requires java <21"));
    }

    @Test
    void warnsWhenRuntimeVersionIsUnavailableRatherThanReportingMismatch() {
        var result = ManifestRuntimeCompatibilityValidator.validate(
                Map.of("requires", Map.of("aqli", ">=1.0.0")),
                new ManifestRuntimeCompatibilityValidator.RuntimeContext("", "25"));

        assertEquals(1, result.warnings().size());
        assertTrue(result.warnings().get(0).contains("could not parse this constraint"));
        assertTrue(result.errors().isEmpty());
    }

    @Test
    void warnsForUnsupportedConstraintSyntaxAndMissingAqliRequirement() {
        var result = ManifestRuntimeCompatibilityValidator.validate(
                Map.of("requires", Map.of("java", ">=17 || <11")),
                RUNTIME);

        assertEquals(2, result.warnings().size());
        assertTrue(result.warnings().stream().anyMatch(w -> w.contains("could not parse this constraint")));
        assertTrue(result.warnings().stream().anyMatch(w -> w.contains("does not declare Aqli runtime or SPI compatibility")));
        assertTrue(result.errors().isEmpty());
    }

    @Test
    void treatsBlankRequirementAsWarningButCountsItAsDeclared() {
        var result = ManifestRuntimeCompatibilityValidator.validate(
                Map.of("requires", Map.of("aqli", " ")),
                RUNTIME);

        assertEquals(1, result.warnings().size());
        assertEquals("Extension manifest requires.aqli is blank", result.warnings().get(0));
    }

    @Test
    void supportsExactVersionsAndWildcardRanges() {
        assertTrue(ManifestRuntimeCompatibilityValidator.checkVersionRequirement("v1.2.3", "1.2.3").compatible());
        assertTrue(ManifestRuntimeCompatibilityValidator.checkVersionRequirement("25.0.1", "25.*").compatible());
        assertTrue(ManifestRuntimeCompatibilityValidator.checkVersionRequirement("25.0.1", "25.x").compatible());
    }
}
