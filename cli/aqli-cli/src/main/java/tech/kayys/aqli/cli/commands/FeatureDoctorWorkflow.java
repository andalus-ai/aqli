package tech.kayys.aqli.cli.commands;

import java.nio.file.Path;
import java.util.List;

import tech.kayys.aqli.cli.commands.features.FeatureInspectionService;
import tech.kayys.aqli.cli.commands.features.FeatureInstallLockService;
import tech.kayys.aqli.cli.commands.features.FeatureMigrationService;
import tech.kayys.aqli.cli.commands.features.FeatureModels.FeatureDoctorReport;
import tech.kayys.aqli.cli.commands.features.FeatureModels.FeatureLegacyPruneReport;
import tech.kayys.aqli.cli.commands.features.FeatureModels.FeatureRepairReport;
import tech.kayys.aqli.cli.commands.features.FeatureSupport;
import tech.kayys.aqli.cli.commands.features.FeatureModels.FeatureDoctorSummary;

/**
 * Coordinates the extension doctor inspection and optional repair sequence.
 *
 * <p>Command parsing and output remain in {@link DoctorCommand}; concrete
 * extension inspection and repair policies remain with their existing owners.</p>
 */
final class FeatureDoctorWorkflow {

    private FeatureDoctorWorkflow() {
    }

    static Result execute(Request request, Operations operations) {
        if (request.dryRun() && !request.repair()) {
            throw new IllegalArgumentException("--dry-run is only valid with --repair");
        }

        List<Path> roots = operations.resolveRoots(request.featurePaths());
        FeatureDoctorReport report = operations.inspectRoots(roots);
        FeatureLegacyPruneReport legacyMigration = operations.inspectLegacyMigration();
        FeatureRepairReport repairReport = null;

        if (request.repair()) {
            repairReport = operations.repairInstallLocks(roots, request.dryRun());
            if (!request.dryRun()) {
                report = operations.inspectRoots(roots);
            }
        }

        return new Result(
                roots,
                report,
                legacyMigration,
                repairReport,
                report.validationSummary(request.strict()));
    }

    static Operations featuresCommandOperations() {
        return new Operations() {
            @Override
            public List<Path> resolveRoots(List<String> featurePaths) {
                return FeatureSupport.runtimeFeatureRoots(featurePaths);
            }

            @Override
            public FeatureDoctorReport inspectRoots(List<Path> roots) {
                return FeatureInspectionService.inspectFeatureRoots(roots);
            }

            @Override
            public FeatureLegacyPruneReport inspectLegacyMigration() {
                return FeatureMigrationService.inspectLegacyMigrationStatus();
            }

            @Override
            public FeatureRepairReport repairInstallLocks(List<Path> roots, boolean dryRun) {
                return FeatureInstallLockService.repairInstallLocks(roots, dryRun);
            }
        };
    }

    record Request(List<String> featurePaths, boolean strict, boolean repair, boolean dryRun) {
        Request {
            featurePaths = featurePaths == null ? List.of() : List.copyOf(featurePaths);
        }
    }

    record Result(
            List<Path> roots,
            FeatureDoctorReport report,
            FeatureLegacyPruneReport legacyMigration,
            FeatureRepairReport repairReport,
            FeatureDoctorSummary summary) {
        Result {
            roots = List.copyOf(roots);
        }
    }

    interface Operations {
        List<Path> resolveRoots(List<String> featurePaths);

        FeatureDoctorReport inspectRoots(List<Path> roots);

        FeatureLegacyPruneReport inspectLegacyMigration();

        FeatureRepairReport repairInstallLocks(List<Path> roots, boolean dryRun);
    }
}
