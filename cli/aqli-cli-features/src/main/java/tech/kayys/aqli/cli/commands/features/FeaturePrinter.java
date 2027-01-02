package tech.kayys.aqli.cli.commands.features;

import java.util.ArrayList;
import tech.kayys.aqli.cli.commands.FeaturesCommand;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static tech.kayys.aqli.cli.commands.features.FeatureModels.*;

/**
 * Formats CLI text and JSON output for extension/feature commands.
 */
public final class FeaturePrinter {

    private FeaturePrinter() {
    }

    public static void printJson(
            List<FeatureRow> features,
            int loadedCount,
            int scannedCount,
            FeatureDoctorReport scanReport,
            FeatureDoctorReport doctorReport) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("type", "aqli_extension_features");
        root.put("count", features.size());
        root.put("loaded_count", loadedCount);
        root.put("scanned_count", scannedCount);
        root.put("features", features.stream().map(FeatureRow::toMap).toList());
        root.put("pipelines", features.stream()
                .filter(feature -> FeaturesCommand.FeatureAdapterKinds.PIPELINE.equals(feature.kind()))
                .map(FeatureRow::toMap)
                .toList());
        if (scanReport != null) {
            root.put("scan", scanReport.toMap());
        }
        if (doctorReport != null) {
            root.put("doctor", doctorReport.toMap());
        }
        try {
            System.out.println(new ObjectMapper()
                    .writerWithDefaultPrettyPrinter()
                    .writeValueAsString(root));
        } catch (Exception e) {
            System.err.println("Failed to write extension JSON: " + e.getMessage());
        }
    }

    public static void printScanSummary(FeatureDoctorReport report) {
        FeatureDoctorSummary summary = report.validationSummary(false);
        System.out.println("Extension Path Scan");
        System.out.println("-------------------");
        System.out.printf("Scanned: %d root(s), %d jar(s), %d ok, %d warning, %d error, %d collision(s), %d ignored legacy path setting(s)%n",
                summary.roots(),
                summary.jars(),
                summary.ok(),
                summary.warning(),
                summary.error(),
                summary.collisions(),
                summary.ignoredLegacyPaths());
    }

    public static void printIndexSummary(FeatureDoctorReport report, boolean strict, Path outputPath) {
        FeatureDoctorSummary summary = report.validationSummary(strict);
        int pipelineProviders = report.jars().stream().mapToInt(jar -> jar.providers().size()).sum();
        int adapterProviders = report.jars().stream().mapToInt(jar -> jar.adapterProviders().size()).sum();
        int modelFamilyProviders = report.jars().stream().mapToInt(jar -> jar.modelFamilyProviders().size()).sum();
        int capabilities = report.jars().stream()
                .map(FeatureJarReport::manifest)
                .mapToInt(manifest -> FeatureManifestSupport.manifestCapabilities(manifest).size())
                .sum();
        System.out.println("Extension Index");
        System.out.println("---------------");
        System.out.printf("Indexed: %d root(s), %d jar(s), %d ok, %d warning, %d error%n",
                summary.roots(), summary.jars(), summary.ok(), summary.warning(), summary.error());
        System.out.printf("Services: %d ModelPipeline provider(s), %d FeatureAdapter provider(s), %d ModelFamilyPlugin provider(s), %d manifest capability entry(ies)%n",
                pipelineProviders, adapterProviders, modelFamilyProviders, capabilities);
        if (outputPath != null) {
            System.out.printf("Wrote index: %s%n", outputPath);
        }
        System.out.println("Native image: include indexed extension jars on the native-image build classpath; JVM runtime can still load them dynamically.");
    }


    public static void printDoctor(FeatureDoctorReport report, boolean strict) {
        FeatureRuntimeContext runtime = FeatureSupport.runtimeCompatibilityContext();
        System.out.println("Extension Path Doctor");
        System.out.println("---------------------");
        System.out.printf("Runtime: Aqli %s, Java %s%n", runtime.aqliVersion(), runtime.javaVersion());
        System.out.printf("Extension loading: %s%n",
                runtime.dynamicExtensionLoading() ? "JVM dynamic jars enabled" : "native image AOT-only");
        if (runtime.nativeImage()) {
            System.out.println("Native image note: extension jars can be inspected here, but runtime pipelines must be included ahead of time.");
        }
        if (!runtime.ignoredLegacyExtensionPaths().isEmpty()) {
            System.out.println("Ignored legacy extension settings:");
            for (String ignored : runtime.ignoredLegacyExtensionPaths()) {
                System.out.printf("  warning   %s%n", ignored);
            }
            System.out.printf("  hint      Use %s or -D%s; legacy feature paths are migration-only.%n",
                    FeatureConstants.EXTENSION_PATH_ENV, FeatureConstants.EXTENSION_PATH_PROPERTY);
        }
        if (report.roots().isEmpty()) {
            System.out.println("No extension roots configured.");
        } else {
            System.out.println("Roots:");
            for (FeatureRootReport root : report.roots()) {
                String kind = root.directory() ? "directory" : root.regularFile() ? "jar" : "missing";
                System.out.printf("  %-9s %s%n", kind, root.path());
            }
        }
        FeatureCollisionReport collisions = report.collisionReport();
        if (!collisions.items().isEmpty()) {
            System.out.println("Collisions:");
            for (FeatureCollisionItem collision : collisions.items()) {
                System.out.printf("  warning   %-22s %s%n", collision.kind(), collision.value());
                for (FeatureCollisionClaim claim : collision.claims()) {
                    System.out.printf("    %s (%s)%n", claim.path(), claim.source());
                }
            }
        }
        if (report.jars().isEmpty()) {
            System.out.println("Jars: none found");
            return;
        }
        System.out.println("Jars:");
        for (FeatureJarReport jar : report.jars()) {
            FeatureJarValidation validation = FeatureValidationService.validateJar(jar, strict);
            String status = validation.status();
            System.out.printf("  %-10s %s%n", status, jar.path());
            if (jar.error() != null) {
                System.out.printf("    error: %s%n", jar.error());
            }
            if (jar.hasManifest()) {
                System.out.printf("    manifest: %s%n", FeatureManifestSupport.manifestSummary(jar.manifest()));
                if (jar.manifestEntryName() != null && !jar.manifestEntryName().isBlank()) {
                    System.out.printf("    manifest entry: %s%n", jar.manifestEntryName());
                }
                String capabilities = FeatureManifestSupport.manifestCapabilitiesSummary(jar.manifest());
                if (!capabilities.isBlank()) {
                    System.out.printf("    capabilities: %s%n", capabilities);
                }
            } else if (jar.manifestError() != null) {
                System.out.printf("    manifest error: %s%n", jar.manifestError());
            }
            if (jar.hasInstallLock()) {
                String hash = String.valueOf(jar.installLock().getOrDefault("sha256", ""));
                System.out.printf("    lock: tracked%s%n", hash.isBlank() ? "" : " sha256=" + FeatureSupport.shortHash(hash));
                printTokenizerLockMetadata(jar, "    ");
            } else {
                printTokenizerArtifactMetadata(jar, "    ");
            }
            for (String provider : jar.providers()) {
                System.out.printf("    provider: %s%n", provider);
            }
            for (String provider : jar.adapterProviders()) {
                System.out.printf("    adapter provider: %s%n", provider);
            }
            for (String provider : jar.modelFamilyProviders()) {
                System.out.printf("    model-family provider: %s%n", provider);
            }
            if (FeatureSupport.modelFamilyOnly(jar)) {
                List<String> pluginInstallErrors = FeatureSupport.modelFamilyPluginInstallReadinessErrors(jar);
                System.out.printf("    plugin install: %s%n",
                        pluginInstallErrors.isEmpty() ? "ready" : "not-ready");
                for (String error : pluginInstallErrors) {
                    System.out.printf("    plugin install error: %s%n", error);
                }
            }
            for (String warning : validation.warnings()) {
                System.out.printf("    warning: %s%n", warning);
            }
            for (String error : validation.errors()) {
                System.out.printf("    error: %s%n", error);
            }
        }
    }

    public static void printLegacyMigrationStatus(FeatureLegacyPruneReport report) {
        if (report == null || !report.shouldPrintMigrationStatus()) {
            return;
        }
        FeatureLegacyPruneSummary summary = report.summary();
        System.out.println("Legacy migration:");
        System.out.printf("  source    %s (migration-only, not a runtime extension path)%n", report.sourceRoot());
        if (summary.wouldArchive() > 0) {
            System.out.printf("  info      %d legacy jar(s) are already represented in %s%n",
                    summary.wouldArchive(), report.targetRoot());
            System.out.println("  next      aqli extensions finalize-migration --dry-run");
        }
        int unpaired = report.unpairedLegacyJarCount();
        if (unpaired > 0) {
            System.out.printf("  info      %d legacy jar(s) are not installed in %s%n",
                    unpaired, report.targetRoot());
            System.out.println("  next      aqli extensions migrate --dry-run");
        }
        if (summary.error() > 0) {
            System.out.printf("  warning   %d legacy migration issue(s) need attention%n", summary.error());
        }
    }

    public static void printRepair(FeatureRepairReport report) {
        FeatureRepairSummary summary = report.summary();
        System.out.println("Extension Lock Repair");
        System.out.println("---------------------");
        System.out.printf("%s: %d operation(s), %d changed, %d unchanged, %d skipped, %d error%n",
                report.dryRun() ? "Dry run" : "Applied",
                summary.operations(),
                summary.changed(),
                summary.unchanged(),
                summary.skipped(),
                summary.error());
        for (FeatureRepairOperation operation : report.operations()) {
            if ("unchanged".equals(operation.status())) {
                continue;
            }
            System.out.printf("  %-12s %-18s %s%n",
                    operation.status(),
                    operation.action(),
                    operation.path());
            if (operation.message() != null && !operation.message().isBlank()) {
                System.out.printf("    %s%n", operation.message());
            }
        }
    }

    public static void printMigration(FeatureMigrationReport report) {
        FeatureMigrationSummary summary = report.summary();
        System.out.println("Extension Migration");
        System.out.println("-------------------");
        System.out.printf("From: %s%n", report.sourceRoot());
        System.out.printf("To:   %s%n", report.targetRoot());
        System.out.printf("%s: %d operation(s), %d copied, %d replaced, %d unchanged, %d skipped, %d error%n",
                report.dryRun() ? "Dry run" : "Applied",
                summary.operations(),
                summary.copied(),
                summary.replaced(),
                summary.unchanged(),
                summary.skipped(),
                summary.error());
        if (report.operations().isEmpty()) {
            System.out.println("No legacy extension jars found.");
            return;
        }
        for (FeatureMigrationOperation operation : report.operations()) {
            System.out.printf("  %-12s %-16s %s%n",
                    operation.status(),
                    operation.action(),
                    operation.target());
            if (operation.message() != null && !operation.message().isBlank()) {
                System.out.printf("    %s%n", operation.message());
            }
            if (operation.backup() != null) {
                System.out.printf("    backup: %s%n", operation.backup().path());
            } else if (operation.wouldBackup()) {
                System.out.println("    backup: would create rollback backup before replacing target jar");
            }
        }
    }

    public static void printLegacyPrune(FeatureLegacyPruneReport report) {
        printLegacyArchiveReport(report, "Legacy Extension Prune", "----------------------");
    }

    public static void printFinalizeMigration(FeatureLegacyPruneReport report) {
        printLegacyArchiveReport(report, "Extension Migration Finalize", "----------------------------");
    }

    public static void printLegacyArchiveReport(FeatureLegacyPruneReport report, String title, String rule) {
        FeatureLegacyPruneSummary summary = report.summary();
        System.out.println(title);
        System.out.println(rule);
        System.out.printf("From: %s%n", report.sourceRoot());
        System.out.printf("To:   %s%n", report.targetRoot());
        if (report.target() != null && !report.target().isBlank()) {
            System.out.printf("Target: %s%n", report.target());
        }
        System.out.printf("%s: %d operation(s), %d archived, %d would archive, %d skipped, %d error%n",
                report.dryRun() ? "Dry run" : "Applied",
                summary.operations(),
                summary.archived(),
                summary.wouldArchive(),
                summary.skipped(),
                summary.error());
        if (report.operations().isEmpty()) {
            System.out.println("No legacy extension jars found.");
            return;
        }
        for (FeatureLegacyPruneOperation operation : report.operations()) {
            System.out.printf("  %-14s %-18s %s%n",
                    operation.status(),
                    operation.action(),
                    operation.source());
            if (operation.matched() != null && !operation.matched().isBlank()) {
                System.out.printf("    preferred: %s%n", operation.matched());
            }
            if (operation.message() != null && !operation.message().isBlank()) {
                System.out.printf("    %s%n", operation.message());
            }
            if (operation.matchReasons() != null && !operation.matchReasons().isEmpty()) {
                System.out.printf("    matches: %s%n", String.join(", ", operation.matchReasons()));
            }
            if (operation.backup() != null) {
                System.out.printf("    backup: %s%n", operation.backup().path());
            } else if (operation.wouldBackup()) {
                System.out.println("    backup: would create rollback backup before archiving legacy jar");
            }
        }
    }

    public static void printBackups(
            Path root,
            String target,
            List<FeatureBackupReport> backups,
            FeatureBackupSummary summary) {
        System.out.println("Extension Backups");
        System.out.println("-----------------");
        System.out.printf("Root: %s%n", root);
        if (target != null && !target.isBlank()) {
            System.out.printf("Target: %s%n", target);
        }
        System.out.printf("Summary: %d backup(s), %d jar filename(s), %.1f KB%n",
                summary.count(),
                summary.filenames(),
                summary.sizeBytes() / 1024.0);
        if (backups.isEmpty()) {
            System.out.println("Backups: none found");
            return;
        }
        System.out.printf("%-24s %-28s %-16s %-16s %s%n",
                "CREATED", "FILENAME", "FEATURE", "REASON", "PATH");
        System.out.println("-".repeat(112));
        for (FeatureBackupReport backup : backups) {
            System.out.printf("%-24s %-28s %-16s %-16s %s%n",
                    FeatureSupport.truncate(backup.createdAt(), 24),
                    FeatureSupport.truncate(backup.filename(), 28),
                    FeatureSupport.truncate(FeatureManifestSupport.manifestValue(backup.jar().manifest(), "id"), 16),
                    FeatureSupport.truncate(backup.reason(), 16),
                    backup.path());
            if (backup.error() != null && !backup.error().isBlank()) {
                System.out.printf("  error: %s%n", backup.error());
            }
        }
    }

    public static void printBackupPrune(FeatureBackupPruneReport report) {
        FeatureBackupPruneSummary summary = report.summary();
        System.out.println("Extension Backup Prune");
        System.out.println("----------------------");
        System.out.printf("%s: keep=%d, %d operation(s), %d kept, %d deleted, %d would delete, %d error%n",
                report.dryRun() ? "Dry run" : "Applied",
                report.keep(),
                summary.operations(),
                summary.kept(),
                summary.deleted(),
                summary.wouldDelete(),
                summary.error());
        for (FeatureBackupPruneOperation operation : report.operations()) {
            if ("unchanged".equals(operation.status())) {
                continue;
            }
            System.out.printf("  %-12s %-16s %s%n",
                    operation.status(),
                    operation.filename(),
                    operation.path());
            if (operation.message() != null && !operation.message().isBlank()) {
                System.out.printf("    %s%n", operation.message());
            }
        }
    }

    public static void printPackageInspect(FeaturePackageReport report) {
        if (report == null) {
            return;
        }
        Map<String, Object> manifest = report.manifest();
        System.out.println("Extension Package");
        System.out.println("-----------------");
        System.out.printf("path:     %s%n", report.path());
        System.out.printf("package:  %s%n", FeatureSupport.firstNonBlank(FeatureManifestSupport.manifestValue(manifest, "id"), "unknown"));
        String version = FeatureManifestSupport.manifestValue(manifest, "version");
        if (!version.isBlank()) {
            System.out.printf("version:  %s%n", version);
        }
        String requiredSpi = "";
        Object requires = manifest == null ? null : manifest.get("requires");
        if (requires instanceof Map<?, ?> requiresMap) {
            Object spi = requiresMap.get("aqli_spi");
            requiredSpi = spi == null ? "" : String.valueOf(spi).trim();
        }
        if (!requiredSpi.isBlank()) {
            System.out.printf("requires: Aqli SPI %s%n", requiredSpi);
        }
        if (report.sizeBytes() >= 0) {
            System.out.printf("size:     %d bytes%n", report.sizeBytes());
        }
        if (report.sha256() != null && !report.sha256().isBlank()) {
            System.out.printf("sha256:   %s%n", report.sha256());
        }
        System.out.printf("artifact: %s%n", report.artifactEntryName());
        if (report.artifactSizeBytes() >= 0) {
            System.out.printf("artifact size:   %d bytes%n", report.artifactSizeBytes());
        }
        if (report.artifactSha256() != null && !report.artifactSha256().isBlank()) {
            System.out.printf("artifact sha256: %s%n", report.artifactSha256());
        }
    }

    public static void printInspect(FeatureJarReport report, FeatureJarValidation validation) {
        FeatureRuntimeContext runtime = FeatureSupport.runtimeCompatibilityContext();
        System.out.println("Extension Jar Inspect");
        System.out.println("---------------------");
        System.out.printf("status: %s%n", validation.status());
        System.out.printf("runtime: Aqli %s, Java %s%n", runtime.aqliVersion(), runtime.javaVersion());
        System.out.printf("path:   %s%n", report.path());
        if (report.hasManifest()) {
            System.out.printf("manifest: %s%n", FeatureManifestSupport.manifestSummary(report.manifest()));
            if (report.manifestEntryName() != null && !report.manifestEntryName().isBlank()) {
                System.out.printf("manifest entry: %s%n", report.manifestEntryName());
            }
            String capabilities = FeatureManifestSupport.manifestCapabilitiesSummary(report.manifest());
            if (!capabilities.isBlank()) {
                System.out.printf("capabilities: %s%n", capabilities);
            }
        } else if (report.manifestError() != null) {
            System.out.printf("manifest error: %s%n", report.manifestError());
        } else {
            System.out.println("manifest: missing");
        }
        if (report.hasInstallLock()) {
            String hash = String.valueOf(report.installLock().getOrDefault("sha256", ""));
            System.out.printf("lock: tracked%s%n", hash.isBlank() ? "" : " sha256=" + FeatureSupport.shortHash(hash));
            printTokenizerLockMetadata(report, "");
        } else {
            printTokenizerArtifactMetadata(report, "");
        }
        if (report.providers().isEmpty()) {
            System.out.println("providers: none");
        } else {
            for (String provider : report.providers()) {
                System.out.printf("provider: %s%n", provider);
            }
        }
        if (report.adapterProviders().isEmpty()) {
            System.out.println("adapter providers: none");
        } else {
            for (String provider : report.adapterProviders()) {
                System.out.printf("adapter provider: %s%n", provider);
            }
        }
        if (report.modelFamilyProviders().isEmpty()) {
            System.out.println("model-family providers: none");
        } else {
            for (String provider : report.modelFamilyProviders()) {
                System.out.printf("model-family provider: %s%n", provider);
            }
        }
        if (report.aqliPluginProviders().isEmpty()) {
            System.out.println("aqli plugin providers: none");
        } else {
            for (String provider : report.aqliPluginProviders()) {
                System.out.printf("aqli plugin provider: %s%n", provider);
            }
        }
        if (report.hasPluginDescriptor()) {
            System.out.printf("plugin descriptor: %s%n", report.pluginDescriptorEntryName());
            String mainClass = FeatureManifestSupport.manifestValue(report.pluginDescriptor(), "mainClass");
            if (!mainClass.isBlank()) {
                System.out.printf("plugin mainClass: %s%n", mainClass);
            }
        } else {
            System.out.println("plugin descriptor: none");
        }
        for (String warning : validation.warnings()) {
            System.out.printf("warning: %s%n", warning);
        }
        for (String error : validation.errors()) {
            System.out.printf("error: %s%n", error);
        }
    }


    public static void printTokenizerLockMetadata(FeatureJarReport jar, String indent) {
        if (jar == null || !jar.hasInstallLock()) {
            return;
        }
        String tokenizerMetadata = tokenizerMetadataLockSummary(jar.installLock());
        if (!tokenizerMetadata.isBlank()) {
            System.out.printf("%stokenizer metadata: %s%n", indent, tokenizerMetadata);
        }
        String tokenizerLockStatus = FeatureManifestSupport.tokenizerInstallLockStatus(jar);
        if (!"not_applicable".equals(tokenizerLockStatus)) {
            System.out.printf("%stokenizer lock: %s%n", indent, tokenizerLockStatus);
        }
    }

    public static void printTokenizerArtifactMetadata(FeatureJarReport jar, String indent) {
        String tokenizerMetadata = tokenizerMetadataArtifactSummary(jar);
        if (!tokenizerMetadata.isBlank()) {
            System.out.printf("%stokenizer metadata: %s%n", indent, tokenizerMetadata);
        }
    }

    public static String tokenizerMetadataArtifactSummary(FeatureJarReport jar) {
        if (jar == null || jar.error() != null) {
            return "";
        }
        try {
            return tokenizerMetadataLockSummary(FeatureInstallLockService.installLockEntry(FeatureSupport.normalize(Path.of(jar.path())), jar));
        } catch (Exception e) {
            return "";
        }
    }

    public static String tokenizerMetadataLockSummary(Map<String, Object> lockEntry) {
        if (lockEntry == null || lockEntry.isEmpty()) {
            return "";
        }
        String status = FeatureSupport.stringValue(lockEntry.get("tokenizer_metadata_status"));
        String reason = FeatureSupport.stringValue(lockEntry.get("tokenizer_metadata_pending_reason"));
        List<String> kinds = FeatureManifestSupport.manifestStringList(lockEntry.get("tokenizer_kinds"));
        if (status.isBlank() && !kinds.isEmpty()) {
            status = "ready";
        }
        if (status.isBlank() && kinds.isEmpty()) {
            return "";
        }
        List<String> parts = new ArrayList<>();
        if (!status.isBlank()) {
            parts.add(status);
        }
        if (!kinds.isEmpty()) {
            parts.add("kinds=" + String.join(",", kinds));
        }
        String summary = String.join(" ", parts);
        return reason.isBlank() ? summary : summary + " (" + reason + ")";
    }

}
