package tech.kayys.aqli.cli.commands.features.diagnostics;

import java.util.List;

/**
 * Aggregates per-JAR validation and readiness states into the extension doctor summary.
 *
 * <p>This calculator is deliberately pure: filesystem inspection, validation, and
 * runtime policy are supplied by the caller as already-computed facts.</p>
 */
public final class FeatureDoctorSummaryCalculator {
    private FeatureDoctorSummaryCalculator() {
    }

    public static Summary calculate(
            int rootCount,
            List<JarStatus> jarStatuses,
            int collisionCount,
            int ignoredLegacyPathCount,
            boolean strict) {
        List<JarStatus> jars = jarStatuses == null ? List.of() : List.copyOf(jarStatuses);
        int ok = 0;
        int warning = 0;
        int error = 0;
        int pluginInstallCandidates = 0;
        int pluginInstallReady = 0;
        int pluginInstallNotReady = 0;
        int tokenizerLockOk = 0;
        int tokenizerLockMissing = 0;
        int tokenizerLockStale = 0;

        for (JarStatus jar : jars) {
            if ("ok".equals(jar.validationStatus())) {
                ok++;
            } else if ("warning".equals(jar.validationStatus())) {
                warning++;
            } else {
                error++;
            }
            if (jar.pluginInstallCandidate()) {
                pluginInstallCandidates++;
                if (jar.pluginInstallReady()) {
                    pluginInstallReady++;
                } else {
                    pluginInstallNotReady++;
                }
            }
            if ("ok".equals(jar.tokenizerLockStatus())) {
                tokenizerLockOk++;
            } else if ("missing".equals(jar.tokenizerLockStatus())) {
                tokenizerLockMissing++;
            } else if ("stale".equals(jar.tokenizerLockStatus())) {
                tokenizerLockStale++;
            }
        }

        int collisions = Math.max(0, collisionCount);
        int ignoredLegacyPaths = Math.max(0, ignoredLegacyPathCount);
        if (strict) {
            error += collisions + ignoredLegacyPaths;
        } else {
            warning += collisions + ignoredLegacyPaths;
        }
        return new Summary(
                Math.max(0, rootCount),
                jars.size(),
                ok,
                warning,
                error,
                collisions,
                ignoredLegacyPaths,
                pluginInstallCandidates,
                pluginInstallReady,
                pluginInstallNotReady,
                tokenizerLockOk,
                tokenizerLockMissing,
                tokenizerLockStale);
    }

    public record JarStatus(
            String validationStatus,
            boolean pluginInstallCandidate,
            boolean pluginInstallReady,
            String tokenizerLockStatus) {
        public JarStatus {
            validationStatus = validationStatus == null ? "error" : validationStatus;
            tokenizerLockStatus = tokenizerLockStatus == null ? "not_applicable" : tokenizerLockStatus;
        }
    }

    public record Summary(
            int roots,
            int jars,
            int ok,
            int warning,
            int error,
            int collisions,
            int ignoredLegacyPaths,
            int pluginInstallCandidates,
            int pluginInstallReady,
            int pluginInstallNotReady,
            int tokenizerLockOk,
            int tokenizerLockMissing,
            int tokenizerLockStale) {
    }
}
