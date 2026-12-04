package tech.kayys.aqli.cli.commands;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

import tech.kayys.aqli.cli.commands.features.diagnostics.FeatureDoctorSummary;
import tech.kayys.aqli.cli.commands.features.diagnostics.FeatureDoctorTerminalPrinter;

import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "doctor", mixinStandardHelpOptions = true,
        description = "Validate runtime extension paths and return a CI-friendly status code")
public final class DoctorCommand implements Callable<Integer> {
    @Option(names = { "--path", "--dir", "--plugin-dir" }, split = ",",
            description = "Additional extension jar or directory path to inspect")
    List<String> featurePaths = new ArrayList<>();

    @Option(names = { "--strict" }, description = "Return non-zero for warnings as well as errors")
    boolean strict;

    @Option(names = { "--json" }, description = "Print doctor report as JSON")
    boolean json;

    @Option(names = { "--repair" }, description = "Refresh feature install locks and remove stale lock entries")
    boolean repair;

    @Option(names = { "--dry-run" }, description = "Preview --repair changes without writing lockfiles")
    boolean dryRun;

    @Override
    public Integer call() {
        try {
            if (dryRun && !repair) {
                throw new IllegalArgumentException("--dry-run is only valid with --repair");
            }
            List<Path> roots = FeaturesCommand.runtimeFeatureRoots(featurePaths);
            FeaturesCommand.FeatureDoctorReport report = FeaturesCommand.inspectFeatureRoots(roots);
            FeaturesCommand.FeatureLegacyPruneReport legacyMigration = FeaturesCommand.inspectLegacyMigrationStatus();
            FeaturesCommand.FeatureRepairReport repairReport = null;
            if (repair) {
                repairReport = FeaturesCommand.repairInstallLocks(roots, dryRun);
                if (!dryRun) {
                    report = FeaturesCommand.inspectFeatureRoots(roots);
                }
            }
            FeatureDoctorSummary summary = report.validationSummary(strict);
            if (json) {
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("action", "doctor");
                result.put("strict", strict);
                result.put("repair_requested", repair);
                result.put("dry_run", dryRun);
                if (repairReport != null) {
                    result.put("repair", repairReport.toMap());
                }
                result.put("doctor", report.toMap(strict));
                result.put("legacy_migration", legacyMigration.toStatusMap());
                FeaturesCommand.printObjectJson(result);
            } else {
                if (repairReport != null) {
                    FeatureDoctorTerminalPrinter.printRepair(repairReport.terminalReport(), System.out);
                    System.out.println();
                }
                FeaturesCommand.printDoctor(report, strict);
                FeatureDoctorTerminalPrinter.printLegacyMigrationStatus(legacyMigration.terminalReport(), System.out);
                FeatureDoctorTerminalPrinter.printSummary(summary, System.out);
            }
            if (repairReport != null && repairReport.hasErrors()) {
                return 1;
            }
            return summary.exitCode();
        } catch (Exception e) {
            if (json) {
                FeaturesCommand.printErrorJson("doctor", e.getMessage());
            } else {
                System.err.println("Failed to inspect extension paths: " + e.getMessage());
            }
            return 1;
        }
    }
}
