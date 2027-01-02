package tech.kayys.aqli.cli.commands.features;

import tech.kayys.aqli.cli.commands.FeaturesCommand;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static tech.kayys.aqli.cli.commands.features.FeatureModels.*;

/**
 * Handles migration and pruning of legacy extension directories.
 */
public final class FeatureMigrationService {

    private FeatureMigrationService() {
    }

    public static FeatureMigrationReport migrateLegacyExtensions(
            Path sourceRoot,
            Path targetRoot,
            boolean force,
            boolean dryRun,
            boolean noBackup) throws java.io.IOException {
        Path source = FeatureSupport.normalize(sourceRoot);
        Path target = FeatureSupport.normalize(targetRoot);
        List<FeatureMigrationOperation> operations = new ArrayList<>();
        if (source.equals(target)) {
            operations.add(FeatureMigrationOperation.error(
                    source,
                    target,
                    "same_directory",
                    "Legacy and preferred extension directories are the same path"));
            return new FeatureMigrationReport(source, target, force, dryRun, operations);
        }
        if (!Files.exists(source)) {
            operations.add(FeatureMigrationOperation.skipped(
                    source,
                    target,
                    "source_missing",
                    "Legacy extension directory does not exist"));
            return new FeatureMigrationReport(source, target, force, dryRun, operations);
        }
        if (!Files.isDirectory(source)) {
            operations.add(FeatureMigrationOperation.error(
                    source,
                    target,
                    "source_not_directory",
                    "Legacy extension path is not a directory"));
            return new FeatureMigrationReport(source, target, force, dryRun, operations);
        }
        if (!dryRun) {
            Files.createDirectories(target);
        }
        try (var stream = Files.list(source)) {
            List<Path> jars = stream
                    .filter(path -> Files.isRegularFile(path) && FeatureSupport.isJar(path))
                    .map(FeatureSupport::normalize)
                    .sorted()
                    .toList();
            for (Path jar : jars) {
                operations.add(migrateLegacyExtensionJar(source, target, jar, force, dryRun, noBackup));
            }
        }
        return new FeatureMigrationReport(source, target, force, dryRun, operations);
    }

    public static FeatureMigrationOperation migrateLegacyExtensionJar(
            Path sourceRoot,
            Path targetRoot,
            Path sourceJar,
            boolean force,
            boolean dryRun,
            boolean noBackup) {
        try {
            FeatureSupport.ensureInside(sourceRoot, sourceJar);
            FeatureJarReport sourceReport = FeatureInspectionService.inspectJar(sourceJar);
            if (sourceReport.error() != null && !sourceReport.error().isBlank()) {
                return FeatureMigrationOperation.error(
                        sourceJar,
                        targetRoot.resolve(sourceJar.getFileName()),
                        "unreadable",
                        "Extension jar is not readable: " + sourceReport.error(),
                        sourceReport);
            }
            String filename = sourceJar.getFileName() == null ? sourceJar.toString() : sourceJar.getFileName().toString();
            Path target = FeatureSupport.normalize(targetRoot.resolve(filename));
            FeatureSupport.ensureInside(targetRoot, target);
            boolean targetExists = Files.exists(target);
            boolean sameContent = targetExists && sameSha256(sourceJar, target);
            if (sameContent) {
                if (!dryRun) {
                    FeatureInstallLockService.writeInstallLockEntry(targetRoot, target, FeatureInspectionService.inspectJar(target));
                }
                return FeatureMigrationOperation.unchanged(
                        sourceJar,
                        target,
                        dryRun,
                        "Target already contains the same extension jar",
                        sourceReport);
            }
            if (targetExists && !force) {
                return FeatureMigrationOperation.skipped(
                        sourceJar,
                        target,
                        "conflict",
                        "Target jar already exists and differs; pass --force to replace",
                        sourceReport);
            }

            FeatureBackupRecord backup = null;
            boolean wouldBackup = targetExists && force && !noBackup;
            if (!dryRun) {
                Files.createDirectories(targetRoot);
                if (wouldBackup) {
                    backup = FeatureBackupService.createFeatureBackup(targetRoot, target, "migrate-replace");
                }
                if (targetExists) {
                    Files.copy(sourceJar, target, StandardCopyOption.REPLACE_EXISTING);
                } else {
                    Files.copy(sourceJar, target);
                }
                FeatureInstallLockService.writeInstallLockEntry(targetRoot, target, FeatureInspectionService.inspectJar(target));
            }
            return FeatureMigrationOperation.copied(
                    sourceJar,
                    target,
                    targetExists,
                    dryRun,
                    backup,
                    dryRun && wouldBackup,
                    dryRun
                            ? (targetExists ? "Target jar would be replaced" : "Extension jar would be copied")
                            : (targetExists ? "Target jar replaced" : "Extension jar copied"),
                    sourceReport);
        } catch (Exception e) {
            Path target = sourceJar.getFileName() == null
                    ? targetRoot.resolve(sourceJar.toString())
                    : targetRoot.resolve(sourceJar.getFileName().toString());
            return FeatureMigrationOperation.error(sourceJar, target, "failed", e.getMessage());
        }
    }

    public static FeatureLegacyPruneReport pruneLegacyExtensions(
            Path sourceRoot,
            Path targetRoot,
            String rawTarget,
            boolean dryRun) throws java.io.IOException {
        return pruneLegacyExtensions(sourceRoot, targetRoot, rawTarget, dryRun, "prune-legacy");
    }

    public static FeatureLegacyPruneReport pruneLegacyExtensions(
            Path sourceRoot,
            Path targetRoot,
            String rawTarget,
            boolean dryRun,
            String backupReason) throws java.io.IOException {
        Path source = FeatureSupport.normalize(sourceRoot);
        Path target = FeatureSupport.normalize(targetRoot);
        List<FeatureLegacyPruneOperation> operations = new ArrayList<>();
        if (source.equals(target)) {
            operations.add(FeatureLegacyPruneOperation.error(
                    source,
                    null,
                    "same_directory",
                    "Legacy and preferred extension directories are the same path"));
            return new FeatureLegacyPruneReport(source, target, rawTarget, dryRun, operations);
        }
        if (!Files.exists(source)) {
            operations.add(FeatureLegacyPruneOperation.skipped(
                    source,
                    null,
                    "source_missing",
                    "Legacy extension directory does not exist",
                    null,
                    null,
                    List.of()));
            return new FeatureLegacyPruneReport(source, target, rawTarget, dryRun, operations);
        }
        if (!Files.isDirectory(source)) {
            operations.add(FeatureLegacyPruneOperation.error(
                    source,
                    null,
                    "source_not_directory",
                    "Legacy extension path is not a directory"));
            return new FeatureLegacyPruneReport(source, target, rawTarget, dryRun, operations);
        }
        if (!Files.isDirectory(target)) {
            operations.add(FeatureLegacyPruneOperation.skipped(
                    source,
                    null,
                    "target_missing",
                    "Preferred extension directory does not exist",
                    null,
                    null,
                    List.of()));
            return new FeatureLegacyPruneReport(source, target, rawTarget, dryRun, operations);
        }

        List<FeatureJarReport> preferredJars = FeatureInspectionService.installedJars(target).stream()
                .map(FeatureInspectionService::inspectJar)
                .filter(report -> report.error() == null || report.error().isBlank())
                .toList();
        try (var stream = Files.list(source)) {
            List<Path> legacyJars = stream
                    .filter(path -> Files.isRegularFile(path) && FeatureSupport.isJar(path))
                    .map(FeatureSupport::normalize)
                    .sorted()
                    .toList();
            for (Path jar : legacyJars) {
                operations.add(pruneLegacyExtensionJar(
                        source,
                        target,
                        jar,
                        preferredJars,
                        rawTarget,
                        dryRun,
                        backupReason));
            }
        }
        return new FeatureLegacyPruneReport(source, target, rawTarget, dryRun, operations);
    }

    public static FeatureLegacyPruneReport inspectLegacyMigrationStatus() {
        Path source = null;
        Path target = null;
        try {
            source = FeatureSupport.legacyInstallDirectory(null);
            target = FeatureSupport.installDirectory(null);
            return pruneLegacyExtensions(source, target, null, true);
        } catch (Exception e) {
            Path resolvedSource = source == null ? FeatureSupport.normalize(Path.of(".", ".aqli", "features")) : source;
            Path resolvedTarget = target == null ? FeatureSupport.normalize(Path.of(".", ".aqli", "extensions")) : target;
            return new FeatureLegacyPruneReport(
                    resolvedSource,
                    resolvedTarget,
                    "",
                    true,
                    List.of(FeatureLegacyPruneOperation.error(
                            resolvedSource,
                            null,
                            "legacy_status_failed",
                            "Legacy migration status could not be inspected: " + e.getMessage())));
        }
    }

    public static FeatureLegacyPruneOperation pruneLegacyExtensionJar(
            Path sourceRoot,
            Path targetRoot,
            Path sourceJar,
            List<FeatureJarReport> preferredJars,
            String rawTarget,
            boolean dryRun,
            String backupReason) {
        try {
            FeatureSupport.ensureInside(sourceRoot, sourceJar);
            FeatureJarReport sourceReport = FeatureInspectionService.inspectJar(sourceJar);
            if (sourceReport.error() != null && !sourceReport.error().isBlank()) {
                return FeatureLegacyPruneOperation.error(
                        sourceJar,
                        null,
                        "unreadable",
                        "Legacy extension jar is not readable: " + sourceReport.error(),
                        sourceReport);
            }
            if (rawTarget != null && !rawTarget.trim().isBlank()
                    && !FeatureInspectionService.matchesTarget(sourceRoot, sourceReport, rawTarget)) {
                return FeatureLegacyPruneOperation.skipped(
                        sourceJar,
                        null,
                        "target_filter",
                        "Legacy jar does not match requested target",
                        sourceReport,
                        null,
                        List.of());
            }

            FeatureJarMatch match = bestPreferredMatch(sourceReport, preferredJars);
            if (match == null) {
                return FeatureLegacyPruneOperation.skipped(
                        sourceJar,
                        null,
                        "no_preferred_match",
                        "No preferred extension jar claims the same identity",
                        sourceReport,
                        null,
                        List.of());
            }

            FeatureBackupRecord backup = null;
            if (!dryRun) {
                backup = FeatureBackupService.createFeatureBackup(sourceRoot, sourceJar, FeatureSupport.firstNonBlank(backupReason, "prune-legacy"));
                Files.delete(sourceJar);
                FeatureInstallLockService.removeInstallLockEntry(sourceRoot, sourceJar);
            }
            return FeatureLegacyPruneOperation.archived(
                    sourceJar,
                    FeatureSupport.normalize(Path.of(match.jar().path())),
                    dryRun,
                    backup,
                    sourceReport,
                    match.jar(),
                    match.reasons());
        } catch (Exception e) {
            return FeatureLegacyPruneOperation.error(sourceJar, null, "failed", e.getMessage());
        }
    }

    public static FeatureJarMatch bestPreferredMatch(FeatureJarReport source, List<FeatureJarReport> preferredJars) {
        if (source == null || preferredJars == null || preferredJars.isEmpty()) {
            return null;
        }
        Set<String> sourceClaims = extensionIdentityClaims(source);
        FeatureJarMatch best = null;
        for (FeatureJarReport preferred : preferredJars) {
            Set<String> preferredClaims = extensionIdentityClaims(preferred);
            List<String> reasons = new ArrayList<>();
            for (String claim : sourceClaims) {
                if (preferredClaims.contains(claim)) {
                    reasons.add(claim);
                }
            }
            if (reasons.isEmpty() || !hasStrongPruneReason(reasons)) {
                continue;
            }
            reasons.sort(String::compareTo);
            FeatureJarMatch match = new FeatureJarMatch(preferred, List.copyOf(reasons));
            if (best == null || match.reasons().size() > best.reasons().size()) {
                best = match;
            }
        }
        return best;
    }

    public static boolean hasStrongPruneReason(List<String> reasons) {
        for (String reason : reasons) {
            if (reason == null || reason.isBlank()) {
                continue;
            }
            if (reason.startsWith("sha256:") || !reason.startsWith("filename:")) {
                return true;
            }
        }
        return false;
    }

    public static Set<String> extensionIdentityClaims(FeatureJarReport jar) {
        Set<String> claims = new LinkedHashSet<>();
        if (jar == null) {
            return claims;
        }
        try {
            Path path = FeatureSupport.normalize(Path.of(jar.path()));
            String filename = path.getFileName() == null ? "" : path.getFileName().toString();
            if (!filename.isBlank()) {
                claims.add("filename:" + filename);
            }
            String hash = FeatureSupport.sha256(path);
            if (!hash.isBlank()) {
                claims.add("sha256:" + hash);
            }
        } catch (Exception ignored) {
            // Hash and filename matching are best-effort; manifest and provider claims still apply.
        }
        Map<String, Object> manifest = jar.manifest();
        addIdentityClaim(claims, "extension_id", FeatureManifestSupport.manifestValue(manifest, "id"));
        for (String provider : jar.providers()) {
            addIdentityClaim(claims, "provider_class", provider);
        }
        for (String provider : jar.adapterProviders()) {
            addIdentityClaim(claims, "adapter_provider_class", provider);
        }
        for (Map<String, Object> capability : FeatureManifestSupport.manifestCapabilities(manifest)) {
            String kind = FeatureManifestSupport.manifestCapabilityKind(capability);
            String id = FeatureManifestSupport.manifestValue(capability, "id");
            if (FeaturesCommand.FeatureAdapterKinds.PIPELINE.equals(kind)) {
                addIdentityClaim(claims, "pipeline_id", id);
            } else if (FeaturesCommand.FeatureAdapterKinds.ADAPTER.equals(kind)) {
                addIdentityClaim(claims, "adapter_id", id);
            } else {
                addIdentityClaim(claims, "feature_id", id);
            }
            addIdentityClaim(claims, "feature_id", id);
            addIdentityClaim(claims, "implementation_class", FeatureManifestSupport.manifestValue(capability, "class"));
            addIdentityClaim(claims, "provider_id", FeatureManifestSupport.manifestValue(capability, "provider"));
        }
        return claims;
    }

    public static void addIdentityClaim(Set<String> claims, String kind, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        claims.add(kind + ":" + value.trim());
    }

    public static boolean sameSha256(Path left, Path right) {
        try {
            return FeatureSupport.sha256(left).equalsIgnoreCase(FeatureSupport.sha256(right));
        } catch (Exception e) {
            return false;
        }
    }

}
