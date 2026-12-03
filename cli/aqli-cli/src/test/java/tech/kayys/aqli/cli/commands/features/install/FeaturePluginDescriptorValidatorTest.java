package tech.kayys.aqli.cli.commands.features.install;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class FeaturePluginDescriptorValidatorTest {

    @Test
    void ignoresAbsentDescriptor() {
        FeaturePluginDescriptorValidator.Result result = FeaturePluginDescriptorValidator.validate(
                Map.of(), null, Map.of(), false, List.of());

        assertTrue(result.warnings().isEmpty());
        assertTrue(result.errors().isEmpty());
    }

    @Test
    void reportsDescriptorParseError() {
        FeaturePluginDescriptorValidator.Result result = FeaturePluginDescriptorValidator.validate(
                Map.of(), "unexpected token", Map.of(), false, List.of());

        assertEquals(List.of("Plugin descriptor is not valid JSON: unexpected token"), result.errors());
    }

    @Test
    void warnsForMissingIdentityAndMainClass() {
        FeaturePluginDescriptorValidator.Result result = FeaturePluginDescriptorValidator.validate(
                Map.of("version", "1"), null, Map.of(), false, List.of());

        assertEquals(List.of(
                "Plugin descriptor is missing 'id'",
                "Plugin descriptor is missing 'mainClass'"), result.warnings());
    }

    @Test
    void rejectsInvalidOrMissingMainClass() {
        FeaturePluginDescriptorValidator.Result invalid = FeaturePluginDescriptorValidator.validate(
                Map.of("id", "sample", "mainClass", "bad..Class"), null, Map.of(), false, List.of());
        FeaturePluginDescriptorValidator.Result missing = FeaturePluginDescriptorValidator.validate(
                Map.of("id", "sample", "mainClass", "org.example.Plugin"), null,
                Map.of("org.example.Plugin", false), false, List.of());

        assertTrue(invalid.errors().get(0).contains("not a valid Java class name"));
        assertTrue(missing.errors().get(0).contains("not found in jar"));
    }

    @Test
    void warnsWhenMainClassIsNotADeclaredPluginProvider() {
        FeaturePluginDescriptorValidator.Result result = FeaturePluginDescriptorValidator.validate(
                Map.of("id", "sample", "mainClass", "org.example.Plugin"),
                null,
                Map.of("org.example.Plugin", true),
                true,
                List.of("org.example.Other"));

        assertEquals(List.of(
                "Plugin descriptor mainClass is not listed in AqliPlugin service providers: org.example.Plugin"),
                result.warnings());
        assertTrue(result.errors().isEmpty());
    }

    @Test
    void acceptsMainClassListedAsPluginProvider() {
        FeaturePluginDescriptorValidator.Result result = FeaturePluginDescriptorValidator.validate(
                Map.of("id", "sample", "mainClass", "org.example.Plugin"),
                null,
                Map.of("org.example.Plugin", true),
                true,
                List.of("org.example.Plugin"));

        assertTrue(result.warnings().isEmpty());
        assertTrue(result.errors().isEmpty());
    }
}
