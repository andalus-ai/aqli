package tech.kayys.aqli.cli.commands.features.install;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class FeatureServiceProviderValidatorTest {

    @Test
    void ignoresServiceEntriesThatAreNotPresent() {
        FeatureServiceProviderValidator.Result result = FeatureServiceProviderValidator.validate(
                List.of(new FeatureServiceProviderValidator.ServiceEntry(
                        false, List.of(), "Pipeline provider", "empty")),
                Map.of());

        assertTrue(result.warnings().isEmpty());
        assertTrue(result.errors().isEmpty());
    }

    @Test
    void reportsPresentServiceEntryWithoutProviders() {
        FeatureServiceProviderValidator.Result result = FeatureServiceProviderValidator.validate(
                List.of(new FeatureServiceProviderValidator.ServiceEntry(
                        true, List.of(), "Pipeline provider", "Pipeline service entry is empty")),
                Map.of());

        assertEquals(List.of("Pipeline service entry is empty"), result.errors());
    }

    @Test
    void reportsInvalidAndMissingProviderClasses() {
        FeatureServiceProviderValidator.Result result = FeatureServiceProviderValidator.validate(
                List.of(new FeatureServiceProviderValidator.ServiceEntry(
                        true,
                        List.of("bad..Provider", "org.example.Missing"),
                        "Pipeline provider",
                        "empty")),
                Map.of("org.example.Missing", false));

        assertEquals(2, result.errors().size());
        assertTrue(result.errors().get(0).contains("not a valid Java class name"));
        assertTrue(result.errors().get(1).contains("class not found in jar"));
    }

    @Test
    void reportsDuplicateProvidersAsWarnings() {
        FeatureServiceProviderValidator.Result result = FeatureServiceProviderValidator.validate(
                List.of(new FeatureServiceProviderValidator.ServiceEntry(
                        true,
                        List.of("org.example.Provider", "org.example.Provider"),
                        "Pipeline provider",
                        "empty")),
                Map.of("org.example.Provider", true));

        assertEquals(List.of("Pipeline provider is duplicated: org.example.Provider"), result.warnings());
        assertTrue(result.errors().isEmpty());
    }

    @Test
    void doesNotTreatUnknownClassPresenceAsMissing() {
        FeatureServiceProviderValidator.Result result = FeatureServiceProviderValidator.validate(
                List.of(new FeatureServiceProviderValidator.ServiceEntry(
                        true, List.of("org.example.Provider"), "Pipeline provider", "empty")),
                Map.of());

        assertTrue(result.errors().isEmpty());
    }
}
