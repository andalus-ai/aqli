package tech.kayys.aqli.cli.commands.features;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FeatureArtifactTargetMatcherTest {
    @TempDir
    Path tempDir;

    private FeatureArtifactTargetMatcher.Artifact artifact() {
        return new FeatureArtifactTargetMatcher.Artifact(
                tempDir.resolve("embedding-extension.jar"),
                "embedding-extension",
                "embedding-plugin",
                "tech.example.EmbeddingPlugin",
                List.of("tech.example.PipelineProvider"),
                List.of("tech.example.AdapterProvider"),
                List.of("tech.example.FamilyProvider"),
                List.of("tech.example.AqliPlugin"),
                List.of("gemma-embedding"),
                List.of("embedding/search"));
    }

    @Test
    void matchesArtifactFilenameStemAndPath() {
        var artifact = artifact();
        assertTrue(FeatureArtifactTargetMatcher.matchesTarget(tempDir, artifact, "embedding-extension.jar"));
        assertTrue(FeatureArtifactTargetMatcher.matchesTarget(tempDir, artifact, "embedding-extension"));
        assertTrue(FeatureArtifactTargetMatcher.matchesTarget(tempDir, artifact, artifact.path().toString()));
    }

    @Test
    void matchesManifestAndPluginIdentity() {
        var artifact = artifact();
        assertTrue(FeatureArtifactTargetMatcher.matchesTarget(tempDir, artifact, "embedding-extension"));
        assertTrue(FeatureArtifactTargetMatcher.matchesTarget(tempDir, artifact, "embedding-plugin"));
        assertTrue(FeatureArtifactTargetMatcher.matchesTarget(tempDir, artifact, "tech.example.EmbeddingPlugin"));
        assertTrue(FeatureArtifactTargetMatcher.matchesTarget(tempDir, artifact, "EmbeddingPlugin"));
    }

    @Test
    void matchesProviderClassesByQualifiedOrSimpleName() {
        var artifact = artifact();
        assertTrue(FeatureArtifactTargetMatcher.matchesTarget(tempDir, artifact, "tech.example.PipelineProvider"));
        assertTrue(FeatureArtifactTargetMatcher.matchesTarget(tempDir, artifact, "AdapterProvider"));
        assertTrue(FeatureArtifactTargetMatcher.matchesTarget(tempDir, artifact, "FamilyProvider"));
        assertTrue(FeatureArtifactTargetMatcher.matchesTarget(tempDir, artifact, "AqliPlugin"));
    }

    @Test
    void matchesModelFamilyAndCapabilityIds() {
        var artifact = artifact();
        assertTrue(FeatureArtifactTargetMatcher.matchesTarget(tempDir, artifact, "gemma-embedding"));
        assertTrue(FeatureArtifactTargetMatcher.matchesTarget(tempDir, artifact, "model-family/gemma-embedding"));
        assertTrue(FeatureArtifactTargetMatcher.matchesTarget(tempDir, artifact, "embedding/search"));
    }

    @Test
    void rejectsBlankAndUnknownTargets() {
        var artifact = artifact();
        assertFalse(FeatureArtifactTargetMatcher.matchesTarget(tempDir, artifact, null));
        assertFalse(FeatureArtifactTargetMatcher.matchesTarget(tempDir, artifact, " "));
        assertFalse(FeatureArtifactTargetMatcher.matchesTarget(tempDir, artifact, "unrelated"));
    }
}
