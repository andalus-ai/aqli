package tech.kayys.aqli.cli.commands.features.diagnostics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

class FeatureDoctorSummaryCalculatorTest {

    @Test
    void aggregatesJarValidationReadinessAndTokenizerStates() {
        FeatureDoctorSummaryCalculator.Summary summary = FeatureDoctorSummaryCalculator.calculate(
                2,
                List.of(
                        new FeatureDoctorSummaryCalculator.JarStatus("ok", true, true, "ok"),
                        new FeatureDoctorSummaryCalculator.JarStatus("warning", true, false, "missing"),
                        new FeatureDoctorSummaryCalculator.JarStatus("error", false, false, "stale")),
                1,
                2,
                false);

        assertEquals(2, summary.roots());
        assertEquals(3, summary.jars());
        assertEquals(1, summary.ok());
        assertEquals(1, summary.warning());
        assertEquals(4, summary.warning());
        assertEquals(1, summary.error());
        assertEquals(1, summary.collisions());
        assertEquals(2, summary.ignoredLegacyPaths());
        assertEquals(2, summary.pluginInstallCandidates());
        assertEquals(1, summary.pluginInstallReady());
        assertEquals(1, summary.pluginInstallNotReady());
        assertEquals(1, summary.tokenizerLockOk());
        assertEquals(1, summary.tokenizerLockMissing());
        assertEquals(1, summary.tokenizerLockStale());
    }

    @Test
    void strictModeCountsCollisionsAndIgnoredLegacyPathsAsErrors() {
        FeatureDoctorSummaryCalculator.Summary summary = FeatureDoctorSummaryCalculator.calculate(
                1,
                List.of(new FeatureDoctorSummaryCalculator.JarStatus("ok", false, false, "not_applicable")),
                2,
                3,
                true);

        assertEquals(5, summary.error());
        assertEquals(0, summary.warning());
    }

    @Test
    void toleratesNullJarStatusListAndClampsNegativeExternalCounts() {
        FeatureDoctorSummaryCalculator.Summary summary = FeatureDoctorSummaryCalculator.calculate(
                0, null, -1, -2, false);

        assertEquals(0, summary.jars());
        assertEquals(0, summary.collisions());
        assertEquals(0, summary.ignoredLegacyPaths());
    }
}
