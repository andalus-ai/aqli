package tech.kayys.aqli.cli.commands;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

import tech.kayys.aqli.cli.commands.features.FeatureModels.FeatureDoctorReport;
import tech.kayys.aqli.cli.commands.features.FeatureModels.FeatureLegacyPruneReport;
import tech.kayys.aqli.cli.commands.features.FeatureModels.FeatureRepairReport;
import tech.kayys.aqli.cli.commands.features.FeatureModels.FeatureDoctorSummary;
import tech.kayys.aqli.cli.commands.features.FeaturePrinter;
import tech.kayys.aqli.cli.commands.features.FeatureSupport;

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
            FeatureDoctorWorkflow.Result workflow = FeatureDoctorWorkflow.execute(
                    new FeatureDoctorWorkflow.Request(featurePaths, strict, repair, dryRun),
                    FeatureDoctorWorkflow.featuresCommandOperations());
            FeatureDoctorReport report = workflow.report();
            FeatureLegacyPruneReport legacyMigration = workflow.legacyMigration();
            FeatureRepairReport repairReport = workflow.repairReport();
            FeatureDoctorSummary summary = workflow.summary();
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
                FeatureSupport.printObjectJson(result);
            } else {
                if (repairReport != null) {
                    FeaturePrinter.printRepair(repairReport);
                    System.out.println();
                }
                FeaturePrinter.printDoctor(report, strict);
                FeaturePrinter.printLegacyMigrationStatus(legacyMigration);
                System.out.printf("%nSummary: %d root(s), %d jar(s), %d ok, %d warning, %d error, %d collision(s), %d ignored legacy path setting(s), %d plugin-ready, %d plugin-not-ready, tokenizer-lock %d ok/%d missing/%d stale%n",
                        summary.roots(),
                        summary.jars(),
                        summary.ok(),
                        summary.warning(),
                        summary.error(),
                        summary.collisions(),
                        summary.ignoredLegacyPaths(),
                        summary.pluginInstallReady(),
                        summary.pluginInstallNotReady(),
                        summary.tokenizerLockOk(),
                        summary.tokenizerLockMissing(),
                        summary.tokenizerLockStale());
            }
            if (repairReport != null && repairReport.hasErrors()) {
                return 1;
            }
            return summary.exitCode();
        } catch (Exception e) {
            if (json) {
                FeatureSupport.printErrorJson("doctor", e.getMessage());
            } else {
                System.err.println("Failed to inspect extension paths: " + e.getMessage());
            }
            return 1;
        }
    }
}
