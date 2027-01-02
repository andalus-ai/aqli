package tech.kayys.aqli.cli.commands.features.backup;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FeatureBackupRetentionPolicyTest {
    @Test
    void keepsNewestBackupsIndependentlyPerFilename() {
        var olderA = backup("a-old", "model-a.jar", "2026-01-01T00:00:00Z");
        var newerA = backup("a-new", "model-a.jar", "2026-02-01T00:00:00Z");
        var onlyB = backup("b-only", "model-b.jar", "2026-01-15T00:00:00Z");

        var plan = FeatureBackupRetentionPolicy.plan(List.of(olderA, onlyB, newerA), 1);

        assertEquals(List.of("a-new", "a-old", "b-only"),
                plan.stream().map(decision -> decision.backup().path()).toList());
        assertEquals(List.of(true, false, true), plan.stream().map(FeatureBackupRetentionPolicy.Decision::keep).toList());
    }

    @Test
    void keepZeroMarksEveryBackupForPruning() {
        var plan = FeatureBackupRetentionPolicy.plan(
                List.of(backup("one", "model.jar", "2026-01-01T00:00:00Z")), 0);

        assertFalse(plan.getFirst().keep());
    }

    @Test
    void usesPathAsDeterministicTieBreakerForEqualTimestamps() {
        var plan = FeatureBackupRetentionPolicy.plan(List.of(
                backup("a", "model.jar", "2026-01-01T00:00:00Z"),
                backup("z", "model.jar", "2026-01-01T00:00:00Z")), 1);

        assertEquals("z", plan.getFirst().backup().path());
        assertTrue(plan.getFirst().keep());
        assertFalse(plan.get(1).keep());
    }

    @Test
    void rejectsNegativeRetentionAndNullEntries() {
        assertThrows(IllegalArgumentException.class, () -> FeatureBackupRetentionPolicy.plan(List.of(), -1));
        assertThrows(NullPointerException.class, () -> FeatureBackupRetentionPolicy.plan(java.util.Arrays.asList((FeatureBackupRetentionPolicy.Backup) null), 1));
    }

    private static FeatureBackupRetentionPolicy.Backup backup(String path, String filename, String createdAt) {
        return new FeatureBackupRetentionPolicy.Backup(path, path + ".json", filename, createdAt);
    }
}
