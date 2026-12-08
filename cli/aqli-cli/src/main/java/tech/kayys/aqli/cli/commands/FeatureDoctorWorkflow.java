package tech.kayys.aqli.cli.commands;

import java.nio.file.Path;
import java.util.List;

import tech.kayys.aqli.cli.commands.features.diagnostics.FeatureDoctorSummary;
import tech.kayys.aqli.cli.commands.features.diagnostics.FeatureRepairReport;
import tech.kayys.aqli.cli.commands.features.diagnostics.FeatureLegacyMigrationReport;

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
        FeaturesCommand.FeatureDoctorReport report = operations.inspectRoots(roots);
        FeatureLegacyMigrationReport legacyMigration = operations.inspectLegacyMigration();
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
                return FeaturesCommand.runtimeFeatureRoots(featurePaths);
            }

            @Override
            public FeaturesCommand.FeatureDoctorReport inspectRoots(List<Path> roots) {
                return FeaturesCommand.inspectFeatureRoots(roots);
            }

            @Override
            public FeatureLegacyMigrationReport inspectLegacyMigration() {
                return FeaturesCommand.inspectLegacyMigrationStatus();
            }

            @Override
            public FeatureRepairReport repairInstallLocks(List<Path> roots, boolean dryRun) {
                return FeaturesCommand.repairInstallLocks(roots, dryRun);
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
            FeaturesCommand.FeatureDoctorReport report,
            FeatureLegacyMigrationReport legacyMigration,
            FeatureRepairReport repairReport,
            FeatureDoctorSummary summary) {
        Result {
            roots = List.copyOf(roots);
        }
    }

    interface Operations {
        List<Path> resolveRoots(List<String> featurePaths);

        FeaturesCommand.FeatureDoctorReport inspectRoots(List<Path> roots);

        FeatureLegacyMigrationReport inspectLegacyMigration();

        FeatureRepairReport repairInstallLocks(List<Path> roots, boolean dryRun);
    }
}
