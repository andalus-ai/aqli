package tech.kayys.aqli.cli.commands.features.diagnostics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class FeatureDoctorReportAssemblerTest {

    @Test
    void assemblesValidationSummaryCollisionsAndJarMapsFromComputedFacts() {
        FeatureCollisionScanner.JarClaims first = new FeatureCollisionScanner.JarClaims(
                "/extensions/one.jar",
                "one",
                List.of("example.PipelineProvider"),
                List.of(),
                List.of(),
                List.of(new FeatureCollisionScanner.CapabilityClaim(
                        "text.generate", "pipeline", "example.Generator", "generator", "pipelines[0]:pipeline")));
        FeatureCollisionScanner.JarClaims second = new FeatureCollisionScanner.JarClaims(
                "/extensions/two.jar",
                "two",
                List.of("example.PipelineProvider"),
                List.of(),
                List.of(),
                List.of(new FeatureCollisionScanner.CapabilityClaim(
                        "text.generate", "pipeline", "example.Generator", "generator", "pipelines[0]:pipeline")));

        FeatureDoctorReportAssembler.Result result = FeatureDoctorReportAssembler.assemble(
                2,
                1,
                false,
                "pipeline.service",
                "adapter.service",
                "model-family.service",
                List.of(
                        new FeatureDoctorReportAssembler.JarFacts(
                                Map.of("path", "/extensions/one.jar"),
                                Map.of("status", "ok"),
                                "ok",
                                false,
                                true,
                                "not_applicable",
                                first),
                        new FeatureDoctorReportAssembler.JarFacts(
                                Map.of("path", "/extensions/two.jar"),
                                Map.of("status", "warning"),
                                "warning",
                                true,
                                false,
                                "missing",
                                second)));

        assertEquals(2, result.summary().get("roots"));
        assertEquals(2, result.summary().get("jars"));
        assertEquals(1, result.summary().get("ok"));
        assertEquals(2, result.summary().get("warning"));
        assertEquals(0, result.summary().get("error"));
        assertEquals(1, result.summary().get("collisions"));
        assertEquals(1, result.summary().get("ignored_legacy_paths"));
        assertEquals(1, result.summary().get("plugin_install_candidates"));
        assertEquals(1, result.summary().get("plugin_install_not_ready"));
        assertEquals(1, result.summary().get("tokenizer_lock_missing"));
        assertEquals(1, result.collisions().items().size());
        assertIterableEquals(
                List.of("path", "validation"),
                result.jars().get(0).keySet());
        assertEquals("ok", result.jars().get(0).get("validation") instanceof Map<?, ?> validation
                ? validation.get("status") : null);
    }

    @Test
    void strictModePromotesCollisionAndLegacyWarningsToErrors() {
        FeatureCollisionScanner.JarClaims first = new FeatureCollisionScanner.JarClaims(
                "/a.jar", "same", List.of(), List.of(), List.of(), List.of());
        FeatureCollisionScanner.JarClaims second = new FeatureCollisionScanner.JarClaims(
                "/b.jar", "same", List.of(), List.of(), List.of(), List.of());

        FeatureDoctorReportAssembler.Result result = FeatureDoctorReportAssembler.assemble(
                0, 1, true, "pipeline", "adapter", "model-family",
                List.of(
                        new FeatureDoctorReportAssembler.JarFacts(Map.of(), Map.of(), "ok", false, true,
                                "not_applicable", first),
                        new FeatureDoctorReportAssembler.JarFacts(Map.of(), Map.of(), "ok", false, true,
                                "not_applicable", second)));

        assertEquals(2, result.summary().get("error"));
        assertEquals(0, result.summary().get("warning"));
    }
}
