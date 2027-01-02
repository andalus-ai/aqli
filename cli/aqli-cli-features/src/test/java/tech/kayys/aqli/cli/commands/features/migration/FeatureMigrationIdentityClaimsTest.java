package tech.kayys.aqli.cli.commands.features.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FeatureMigrationIdentityClaimsTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void extractsPathAndMetadataClaims() throws Exception {
        Path artifact = temporaryDirectory.resolve("legacy-extension.jar");
        Files.writeString(artifact, "artifact-content");

        Set<String> claims = FeatureMigrationIdentityClaims.extract(
                artifact,
                " demo.extension ",
                List.of("demo.Provider", "demo.Provider"),
                List.of("demo.AdapterProvider"),
                List.of(new FeatureMigrationIdentityClaims.Capability(
                        "pipeline", "demo.pipeline", "demo.Pipeline", "demo.provider")));

        assertTrue(claims.contains("filename:legacy-extension.jar"));
        assertTrue(claims.stream().anyMatch(value -> value.startsWith("sha256:")));
        assertTrue(claims.contains("extension_id:demo.extension"));
        assertTrue(claims.contains("provider_class:demo.Provider"));
        assertTrue(claims.contains("adapter_provider_class:demo.AdapterProvider"));
        assertTrue(claims.contains("pipeline_id:demo.pipeline"));
        assertTrue(claims.contains("feature_id:demo.pipeline"));
        assertTrue(claims.contains("implementation_class:demo.Pipeline"));
        assertTrue(claims.contains("provider_id:demo.provider"));
        assertEquals(1, claims.stream().filter("provider_class:demo.Provider"::equals).count());
    }

    @Test
    void usesAdapterAndGenericFeatureIdentityKinds() {
        Set<String> claims = FeatureMigrationIdentityClaims.extract(
                null,
                null,
                null,
                null,
                List.of(
                        new FeatureMigrationIdentityClaims.Capability("adapter", "adapter.id", null, null),
                        new FeatureMigrationIdentityClaims.Capability("model-family", "family.id", null, null)));

        assertTrue(claims.contains("adapter_id:adapter.id"));
        assertTrue(claims.contains("feature_id:adapter.id"));
        assertTrue(claims.contains("feature_id:family.id"));
        assertFalse(claims.stream().anyMatch(value -> value.startsWith("filename:")));
        assertFalse(claims.stream().anyMatch(value -> value.startsWith("sha256:")));
    }

    @Test
    void toleratesMissingArtifactAndPartialMetadata() {
        Set<String> claims = FeatureMigrationIdentityClaims.extract(
                temporaryDirectory.resolve("missing.jar"),
                " ",
                Arrays.asList(null, "", " provider "),
                null,
                Arrays.asList(null, new FeatureMigrationIdentityClaims.Capability("pipeline", "", "", "")));

        assertEquals(Set.of("filename:missing.jar", "provider_class:provider"), claims);
    }

    @Test
    void returnsEmptyClaimsForNullInputs() {
        assertEquals(Set.of(), FeatureMigrationIdentityClaims.extract(null, null, null, null, null));
    }
}
