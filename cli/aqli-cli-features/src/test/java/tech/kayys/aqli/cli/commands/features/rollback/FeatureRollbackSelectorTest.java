package tech.kayys.aqli.cli.commands.features.rollback;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class FeatureRollbackSelectorTest {
    @Test
    void selectsLatestFromNewestFirstCandidates() {
        Path older = Path.of("/backups/20260101--demo.jar");
        Path newer = Path.of("/backups/20260201--demo.jar");
        assertEquals(newer, FeatureRollbackSelector.selectByFilename(
                "demo.jar", null, List.of(newer, older), ignored -> false));
    }

    @Test
    void selectsRequestedBackupByFilenameOrStem() {
        Path requested = Path.of("/backups/20260101--demo.jar");
        assertEquals(requested, FeatureRollbackSelector.selectByFilename(
                "demo.jar", "20260101--demo", List.of(requested), ignored -> false));
    }

    @Test
    void allowsOnlyCallerValidatedExplicitBackupPaths() {
        Path explicit = Path.of("/trusted/backups/selected.jar");
        AtomicBoolean checked = new AtomicBoolean();
        Path selected = FeatureRollbackSelector.selectByFilename(
                "demo.jar", explicit.toString(), List.of(Path.of("/backups/other.jar")), candidate -> {
                    checked.set(true);
                    return candidate.equals(explicit);
                });
        assertEquals(explicit, selected);
        assertTrue(checked.get());
    }

    @Test
    void rejectsUnvalidatedExplicitPathsAndMissingBackups() {
        assertThrows(IllegalArgumentException.class, () -> FeatureRollbackSelector.selectByFilename(
                "demo.jar", "/outside/backup.jar", List.of(Path.of("/backups/other.jar")), ignored -> false));
        assertThrows(IllegalArgumentException.class, () -> FeatureRollbackSelector.selectByFilename(
                "demo.jar", null, List.of(), ignored -> false));
    }

    @Test
    void selectsNewestMatchingMetadataCandidateAndPreservesItsTarget() {
        Path target = Path.of("/extensions/demo.jar");
        var older = new FeatureRollbackSelector.BackupCandidate(
                target, Path.of("/backups/demo/20260101--demo.jar"));
        var newer = new FeatureRollbackSelector.BackupCandidate(
                target, Path.of("/backups/demo/20260201--demo.jar"));

        var selected = FeatureRollbackSelector.selectByMetadata(List.of(older, newer), "latest").orElseThrow();

        assertEquals(target, selected.targetPath());
        assertEquals(newer.backupPath(), selected.backupPath());
    }

    @Test
    void metadataSelectionHonorsRequestedBackupName() {
        var older = new FeatureRollbackSelector.BackupCandidate(
                Path.of("/extensions/demo.jar"), Path.of("/backups/demo/20260101--demo.jar"));
        var newer = new FeatureRollbackSelector.BackupCandidate(
                Path.of("/extensions/demo.jar"), Path.of("/backups/demo/20260201--demo.jar"));

        assertEquals(older.backupPath(),
                FeatureRollbackSelector.selectByMetadata(List.of(older, newer), "20260101--demo")
                        .orElseThrow().backupPath());
    }

    @Test
    void returnsEmptyWhenNoMetadataCandidateMatchesRequestedBackup() {
        var candidate = new FeatureRollbackSelector.BackupCandidate(
                Path.of("/extensions/demo.jar"), Path.of("/backups/demo/20260101--demo.jar"));
        assertTrue(FeatureRollbackSelector.selectByMetadata(List.of(candidate), "missing").isEmpty());
    }
}
