package tech.kayys.aqli.cli.commands.features.diagnostics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class FeatureRepairReportTest {

    @Test
    void summarizesRepairStatusesAndPreservesJsonFieldOrder() {
        FeatureRepairReport report = new FeatureRepairReport(false, List.of(
                new FeatureRepairReport.Operation("/extensions", "/extensions/a.jar", "refresh", "changed", null),
                new FeatureRepairReport.Operation("/extensions", "/extensions/b.jar", "keep", "unchanged", null),
                new FeatureRepairReport.Operation("/extensions", "/extensions/c.jar", "skip", "skipped", "not eligible"),
                FeatureRepairReport.Operation.error(
                        Path.of("/extensions"), Path.of("/extensions/d.jar"), "repair", "unreadable")));

        assertEquals(new FeatureRepairReport.Summary(4, 1, 1, 1, 1), report.summary());
        assertTrue(report.hasErrors());
        assertEquals(List.of("dry_run", "summary", "operations"), List.copyOf(report.toMap().keySet()));
        assertEquals(List.of("operations", "changed", "unchanged", "skipped", "error"),
                List.copyOf(report.summary().toMap().keySet()));
        assertEquals(new LinkedHashMap<>(Map.of(
                "operations", 4, "changed", 1, "unchanged", 1, "skipped", 1, "error", 1)),
                report.summary().toMap());
    }

    @Test
    void mapsDryRunStatusAndTerminalProjectionWithoutChangingOperationOrder() {
        FeatureRepairReport report = new FeatureRepairReport(true, List.of(
                new FeatureRepairReport.Operation("/extensions", "/extensions/a.jar", "refresh", "would_change", null),
                new FeatureRepairReport.Operation("/extensions", "/extensions/b.jar", "keep", "unchanged", null)));

        assertFalse(report.hasErrors());
        assertEquals(List.of("/extensions/a.jar", "/extensions/b.jar"),
                report.terminalReport().operations().stream()
                        .map(FeatureDoctorTerminalPrinter.RepairOperation::path)
                        .toList());
        assertEquals(1, report.summary().changed());
        assertTrue(report.toMap().containsKey("dry_run"));
    }

    @Test
    void normalizesNullOperationListsToAnEmptyImmutableList() {
        FeatureRepairReport report = new FeatureRepairReport(false, null);

        assertTrue(report.operations().isEmpty());
        assertEquals(0, report.summary().operations());
        assertFalse(report.hasErrors());
    }
}
