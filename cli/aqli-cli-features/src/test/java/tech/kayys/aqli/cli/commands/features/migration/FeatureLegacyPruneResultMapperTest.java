package tech.kayys.aqli.cli.commands.features.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class FeatureLegacyPruneResultMapperTest {
    @Test
    void mapsUnreadableArtifactToCliNeutralErrorOutcome() {
        var mapped = map(FeatureLegacyPruneService.Status.UNREADABLE, "source", null, List.of(), false, null, null);

        assertEquals(FeatureLegacyPruneResultMapper.Kind.ERROR, mapped.kind());
        assertEquals("unreadable", mapped.action());
        assertEquals("source", mapped.source());
        assertNull(mapped.match());
    }

    @Test
    void mapsTargetFilteredArtifactToSkippedOutcome() {
        var mapped = map(FeatureLegacyPruneService.Status.TARGET_FILTERED, "source", null, List.of(), false, null, null);

        assertEquals(FeatureLegacyPruneResultMapper.Kind.SKIPPED, mapped.kind());
        assertEquals("target_filter", mapped.action());
    }

    @Test
    void mapsMissingPreferredMatchToSkippedOutcome() {
        var mapped = map(FeatureLegacyPruneService.Status.NO_PREFERRED_MATCH, "source", null, List.of(), false, null, null);

        assertEquals(FeatureLegacyPruneResultMapper.Kind.SKIPPED, mapped.kind());
        assertEquals("no_preferred_match", mapped.action());
    }

    @Test
    void mapsArchivedArtifactAndPreservesBackupAndMatchEvidence() {
        var reasons = List.of("sha256", "extension_id");
        var mapped = map(FeatureLegacyPruneService.Status.ARCHIVED, "source", "preferred", reasons,
                true, "backup", null);

        assertEquals(FeatureLegacyPruneResultMapper.Kind.ARCHIVED, mapped.kind());
        assertEquals("archive", mapped.action());
        assertEquals("preferred", mapped.match());
        assertEquals(reasons, mapped.matchReasons());
        assertEquals(true, mapped.dryRun());
        assertEquals("backup", mapped.backup());
    }

    @Test
    void mapsFailedExecutionAndPreservesFailureMessage() {
        var mapped = map(FeatureLegacyPruneService.Status.FAILED, null, null, List.of(),
                false, null, "disk failure");

        assertEquals(FeatureLegacyPruneResultMapper.Kind.ERROR, mapped.kind());
        assertEquals("failed", mapped.action());
        assertEquals("disk failure", mapped.error());
    }

    private static FeatureLegacyPruneResultMapper.Outcome<String, String> map(
            FeatureLegacyPruneService.Status status,
            String source,
            String match,
            List<String> reasons,
            boolean dryRun,
            String backup,
            String error) {
        return FeatureLegacyPruneResultMapper.map(
                new FeatureLegacyPruneService.Result<>(status, source, match, reasons, dryRun, backup, error));
    }
}
