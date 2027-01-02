package tech.kayys.aqli.cli.commands.features.identity;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FeatureArtifactTargetMatcherTest {
    @TempDir
    Path tempDir;

    private FeatureArtifactTargetMatcher.ArtifactIdentity artifact() {
        return new FeatureArtifactTargetMatcher.ArtifactIdentity(
                tempDir.resolve("extension-bundle.jar").toString(),
                "extension.bundle",
                "plugin.bundle",
                "example.plugins.BundlePlugin",
                List.of("example.pipeline.TextPipeline"),
                List.of("example.adapter.AudioAdapter"),
                List.of("example.family.ModelFamily"),
                List.of("example.plugin.RuntimePlugin"),
                List.of("gemma-family"),
                List.of("embedding.generate"));
    }

    @Test
    void matchesArtifactFilenameStemAndNormalizedPath() {
        var artifact = artifact();
        assertTrue(FeatureArtifactTargetMatcher.matches(tempDir, "extension-bundle.jar", artifact));
        assertTrue(FeatureArtifactTargetMatcher.matches(tempDir, "extension-bundle", artifact));
        assertTrue(FeatureArtifactTargetMatcher.matches(
                tempDir, tempDir.resolve("extension-bundle.jar").toString(), artifact));
    }

    @Test
    void matchesManifestAndPluginDescriptorIdentities() {
        var artifact = artifact();
        assertTrue(FeatureArtifactTargetMatcher.matches(tempDir, "extension.bundle", artifact));
        assertTrue(FeatureArtifactTargetMatcher.matches(tempDir, "plugin.bundle", artifact));
        assertTrue(FeatureArtifactTargetMatcher.matches(tempDir, "BundlePlugin", artifact));
    }

    @Test
    void matchesProviderNamesAndSimpleClassNamesAcrossServiceTypes() {
        var artifact = artifact();
        assertTrue(FeatureArtifactTargetMatcher.matches(tempDir, "TextPipeline", artifact));
        assertTrue(FeatureArtifactTargetMatcher.matches(tempDir, "AudioAdapter", artifact));
        assertTrue(FeatureArtifactTargetMatcher.matches(tempDir, "ModelFamily", artifact));
        assertTrue(FeatureArtifactTargetMatcher.matches(tempDir, "RuntimePlugin", artifact));
    }

    @Test
    void matchesModelFamilyAndCapabilityIds() {
        var artifact = artifact();
        assertTrue(FeatureArtifactTargetMatcher.matches(tempDir, "gemma-family", artifact));
        assertTrue(FeatureArtifactTargetMatcher.matches(tempDir, "model-family/gemma-family", artifact));
        assertTrue(FeatureArtifactTargetMatcher.matches(tempDir, "embedding.generate", artifact));
    }

    @Test
    void rejectsBlankAndUnmatchedTargets() {
        var artifact = artifact();
        assertFalse(FeatureArtifactTargetMatcher.matches(tempDir, " ", artifact));
        assertFalse(FeatureArtifactTargetMatcher.matches(tempDir, "unknown-extension", artifact));
    }

    @Test
    void doesNotAcceptAnUnrelatedAbsolutePath() {
        var artifact = artifact();
        Path outside = tempDir.getParent().resolve("other.jar");
        assertFalse(FeatureArtifactTargetMatcher.matches(tempDir, outside.toString(), artifact));
    }
}
