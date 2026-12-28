package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import tech.kayys.aqli.cli.commands.features.FeatureModels.FeatureDoctorReport;
import tech.kayys.aqli.cli.commands.features.FeatureModels.FeatureLegacyPruneReport;
import tech.kayys.aqli.cli.commands.features.FeatureModels.FeatureRepairReport;

class FeatureDoctorWorkflowTest {

    @Test
    void rejectsDryRunWithoutRepairBeforeInvokingOperations() {
        AtomicInteger calls = new AtomicInteger();

        assertThrows(IllegalArgumentException.class, () -> FeatureDoctorWorkflow.execute(
                new FeatureDoctorWorkflow.Request(List.of(), false, false, true),
                operations(calls, new AtomicInteger())));

        assertEquals(0, calls.get());
    }

    @Test
    void repairsThenReinspectsOnlyWhenChangesMayHaveBeenApplied() {
        AtomicInteger calls = new AtomicInteger();
        AtomicInteger inspections = new AtomicInteger();
        FeatureDoctorWorkflow.Operations operations = new FeatureDoctorWorkflow.Operations() {
            @Override
            public List<Path> resolveRoots(List<String> featurePaths) {
                calls.incrementAndGet();
                return List.of(Path.of("/extensions"));
            }

            @Override
            public FeatureDoctorReport inspectRoots(List<Path> roots) {
                inspections.incrementAndGet();
                return emptyDoctorReport();
            }

            @Override
            public FeatureLegacyPruneReport inspectLegacyMigration() {
                calls.incrementAndGet();
                return emptyLegacyReport();
            }

            @Override
            public FeatureRepairReport repairInstallLocks(List<Path> roots, boolean dryRun) {
                calls.incrementAndGet();
                assertFalse(dryRun);
                return new FeatureRepairReport(false, List.of());
            }
        };

        FeatureDoctorWorkflow.Result result = FeatureDoctorWorkflow.execute(
                new FeatureDoctorWorkflow.Request(List.of("--extra"), false, true, false), operations);

        assertEquals(2, inspections.get());
        assertEquals(3, calls.get());
        assertEquals(List.of(Path.of("/extensions")), result.roots());
        assertTrue(result.repairReport() != null);
    }

    @Test
    void dryRunDoesNotReinspectAfterRepairPreview() {
        AtomicInteger inspections = new AtomicInteger();
        FeatureDoctorWorkflow.Operations operations = new FeatureDoctorWorkflow.Operations() {
            @Override
            public List<Path> resolveRoots(List<String> featurePaths) {
                return List.of(Path.of("/extensions"));
            }

            @Override
            public FeatureDoctorReport inspectRoots(List<Path> roots) {
                inspections.incrementAndGet();
                return emptyDoctorReport();
            }

            @Override
            public FeatureLegacyPruneReport inspectLegacyMigration() {
                return emptyLegacyReport();
            }

            @Override
            public FeatureRepairReport repairInstallLocks(List<Path> roots, boolean dryRun) {
                assertTrue(dryRun);
                return new FeatureRepairReport(true, List.of());
            }
        };

        FeatureDoctorWorkflow.Result result = FeatureDoctorWorkflow.execute(
                new FeatureDoctorWorkflow.Request(List.of(), true, true, true), operations);

        assertEquals(1, inspections.get());
        assertTrue(result.repairReport().dryRun());
    }

    private static FeatureDoctorWorkflow.Operations operations(
            AtomicInteger calls, AtomicInteger inspections) {
        return new FeatureDoctorWorkflow.Operations() {
            @Override
            public List<Path> resolveRoots(List<String> featurePaths) {
                calls.incrementAndGet();
                return List.of();
            }

            @Override
            public FeatureDoctorReport inspectRoots(List<Path> roots) {
                inspections.incrementAndGet();
                return emptyDoctorReport();
            }

            @Override
            public FeatureLegacyPruneReport inspectLegacyMigration() {
                calls.incrementAndGet();
                return emptyLegacyReport();
            }

            @Override
            public FeatureRepairReport repairInstallLocks(List<Path> roots, boolean dryRun) {
                calls.incrementAndGet();
                return new FeatureRepairReport(dryRun, List.of());
            }
        };
    }

    private static FeatureDoctorReport emptyDoctorReport() {
        return new FeatureDoctorReport(List.of(), List.of());
    }

    private static FeatureLegacyPruneReport emptyLegacyReport() {
        return new FeatureLegacyPruneReport(
                Path.of("/legacy/features"), Path.of("/extensions"), "", true, List.of());
    }
}
