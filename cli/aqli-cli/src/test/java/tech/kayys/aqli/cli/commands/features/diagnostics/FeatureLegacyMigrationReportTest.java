package tech.kayys.aqli.cli.commands.features.diagnostics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class FeatureLegacyMigrationReportTest {

    @Test
    void computesMigrationStatusAndNextStepFromLegacyJarOperations() {
        FeatureLegacyMigrationReport report = report(List.of(
                operation("archived", "archive", true),
                operation("skipped", "no_preferred_match", true)));

        assertEquals(2, report.summary().operations());
        assertEquals(1, report.summary().archived());
        assertEquals(1, report.unpairedLegacyJarCount());
        assertEquals("migration_available", report.toStatusMap().get("status"));
        assertEquals("aqli extensions migrate --dry-run", report.toStatusMap().get("next_step"));
        assertTrue(report.shouldPrintMigrationStatus());
    }

    @Test
    void prioritizesErrorsThenCleanupThenMigration() {
        FeatureLegacyMigrationReport error = report(List.of(operation("error", "unreadable", true)));
        assertEquals("needs_attention", error.toStatusMap().get("status"));
        assertTrue(error.hasErrors());

        FeatureLegacyMigrationReport cleanup = report(List.of(operation("would_archive", "archive", true)));
        assertEquals("cleanup_available", cleanup.toStatusMap().get("status"));
        assertEquals("aqli extensions finalize-migration --dry-run", cleanup.toStatusMap().get("next_step"));
    }

    @Test
    void preservesJsonFieldOrderAndFiltersStatusOperationsToLegacyJars() {
        FeatureLegacyMigrationReport report = report(List.of(
                operation("skipped", "target_filter", false),
                operation("skipped", "no_preferred_match", true)));

        assertEquals(List.of("action", "source_root", "target_root", "target", "dry_run", "lockfile", "summary", "operations"),
                List.copyOf(report.toMap().keySet()));
        assertEquals(List.of("source_root", "target_root", "runtime_scanned", "status", "summary",
                        "unpaired_legacy_jars", "next_step", "operations"),
                List.copyOf(report.toStatusMap().keySet()));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> statusOperations = (List<Map<String, Object>>) report.toStatusMap().get("operations");
        assertEquals(1, statusOperations.size());
        assertEquals("no_preferred_match", statusOperations.get(0).get("action"));
    }

    @Test
    void projectsTerminalStatusAndNormalizesNullOperations() {
        FeatureLegacyMigrationReport empty = report(null);
        assertFalse(empty.shouldPrintMigrationStatus());
        assertFalse(empty.hasErrors());
        assertEquals(0, empty.summary().operations());
        assertFalse(empty.terminalReport().shouldPrint());

        FeatureLegacyMigrationReport withUnpaired = report(List.of(operation("skipped", "no_preferred_match", true)));
        assertTrue(withUnpaired.terminalReport().shouldPrint());
        assertEquals(1, withUnpaired.terminalReport().unpaired());
    }

    private static FeatureLegacyMigrationReport report(List<FeatureLegacyMigrationReport.Operation> operations) {
        return new FeatureLegacyMigrationReport(
                "/legacy/features", "/extensions", "", true,
                "/extensions/aqli-extensions.lock.json", operations);
    }

    private static FeatureLegacyMigrationReport.Operation operation(String status, String action, boolean hasJar) {
        return new FeatureLegacyMigrationReport.Operation(
                "/legacy/features/model.jar", "", action, status, "detail",
                false, false, null, hasJar ? Map.of("id", "model") : null, null, List.of());
    }
}
