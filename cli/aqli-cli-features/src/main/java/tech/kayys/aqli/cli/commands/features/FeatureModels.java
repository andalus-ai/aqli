package tech.kayys.aqli.cli.commands.features;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Data models, reports, and summaries for extension/feature management.
 */
public final class FeatureModels {

    private FeatureModels() {
    }

    public static record FeatureRow(
            String id,
            String name,
            String version,
            String kind,
            String family,
            List<String> inputs,
            List<String> outputs,
            List<String> tags,
            Map<String, Object> metadata,
            int priority,
            String source,
            String className,
            String codeSource) {
        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("id", id);
            value.put("name", name);
            value.put("version", version);
            value.put("kind", kind);
            value.put("family", family);
            value.put("inputs", inputs);
            value.put("outputs", outputs);
            value.put("tags", tags);
            value.put("metadata", metadata);
            value.put("priority", priority);
            value.put("source", source);
            value.put("class", className);
            value.put("code_source", codeSource);
            return value;
        }
    }

    public static record FeatureRootReport(
            String path,
            boolean exists,
            boolean directory,
            boolean regularFile) {
        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("path", path);
            value.put("exists", exists);
            value.put("directory", directory);
            value.put("regular_file", regularFile);
            return value;
        }
    }

    public static record FeatureJarReport(
            String path,
            boolean hasServiceEntry,
            List<String> providers,
            boolean hasAdapterServiceEntry,
            List<String> adapterProviders,
            boolean hasModelFamilyServiceEntry,
            List<String> modelFamilyProviders,
            boolean hasAqliPluginServiceEntry,
            List<String> aqliPluginProviders,
            Map<String, Object> pluginDescriptor,
            String pluginDescriptorEntryName,
            String pluginDescriptorError,
            Map<String, Object> manifest,
            String manifestEntryName,
            String manifestError,
            Map<String, Boolean> classPresence,
            Map<String, Object> installLock,
            List<String> installLockWarnings,
            String error) {
        public boolean hasManifest() {
            return manifest != null && !manifest.isEmpty();
        }

        public boolean hasPluginDescriptor() {
            return pluginDescriptor != null && !pluginDescriptor.isEmpty();
        }

        public boolean hasInstallLock() {
            return installLock != null && !installLock.isEmpty();
        }

        public FeatureJarReport withPath(String displayPath) {
            return new FeatureJarReport(
                    displayPath,
                    hasServiceEntry,
                    providers,
                    hasAdapterServiceEntry,
                    adapterProviders,
                    hasModelFamilyServiceEntry,
                    modelFamilyProviders,
                    hasAqliPluginServiceEntry,
                    aqliPluginProviders,
                    pluginDescriptor,
                    pluginDescriptorEntryName,
                    pluginDescriptorError,
                    manifest,
                    manifestEntryName,
                    manifestError,
                    classPresence,
                    installLock,
                    installLockWarnings,
                    error);
        }

        public FeatureJarReport withInstallLock(Map<String, Object> lock, List<String> warnings) {
            return new FeatureJarReport(
                    path,
                    hasServiceEntry,
                    providers,
                    hasAdapterServiceEntry,
                    adapterProviders,
                    hasModelFamilyServiceEntry,
                    modelFamilyProviders,
                    hasAqliPluginServiceEntry,
                    aqliPluginProviders,
                    pluginDescriptor,
                    pluginDescriptorEntryName,
                    pluginDescriptorError,
                    manifest,
                    manifestEntryName,
                    manifestError,
                    classPresence,
                    lock == null ? Map.of() : Map.copyOf(lock),
                    warnings == null ? List.of() : List.copyOf(warnings),
                    error);
        }

        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("path", path);
            value.put("has_service_entry", hasServiceEntry);
            value.put("providers", providers);
            value.put("has_adapter_service_entry", hasAdapterServiceEntry);
            value.put("adapter_providers", adapterProviders);
            value.put("has_model_family_service_entry", hasModelFamilyServiceEntry);
            value.put("model_family_providers", modelFamilyProviders);
            value.put("has_aqli_plugin_service_entry", hasAqliPluginServiceEntry);
            value.put("aqli_plugin_providers", aqliPluginProviders);
            boolean pluginInstallCandidate = FeatureSupport.modelFamilyOnly(this);
            value.put("plugin_install_candidate", pluginInstallCandidate);
            if (pluginInstallCandidate) {
                List<String> pluginInstallErrors = FeatureSupport.modelFamilyPluginInstallReadinessErrors(this);
                value.put("plugin_install_ready", pluginInstallErrors.isEmpty());
                value.put("plugin_install_errors", pluginInstallErrors);
            }
            value.put("has_plugin_descriptor", hasPluginDescriptor());
            if (pluginDescriptorEntryName != null && !pluginDescriptorEntryName.isBlank()) {
                value.put("plugin_descriptor_entry", pluginDescriptorEntryName);
            }
            if (hasPluginDescriptor()) {
                value.put("plugin_descriptor", pluginDescriptor);
            }
            if (pluginDescriptorError != null && !pluginDescriptorError.isBlank()) {
                value.put("plugin_descriptor_error", pluginDescriptorError);
            }
            value.put("has_manifest", hasManifest());
            if (manifestEntryName != null && !manifestEntryName.isBlank()) {
                value.put("manifest_entry", manifestEntryName);
            }
            if (hasManifest()) {
                value.put("manifest", manifest);
            }
            if (manifestError != null && !manifestError.isBlank()) {
                value.put("manifest_error", manifestError);
            }
            if (classPresence != null && !classPresence.isEmpty()) {
                value.put("class_presence", classPresence);
            }
            Map<String, Object> artifactTokenizerMetadata = FeatureManifestSupport.tokenizerArtifactMetadata(pluginDescriptor, manifest);
            if (FeatureManifestSupport.hasTokenizerMetadata(artifactTokenizerMetadata)) {
                value.put("artifact_tokenizer_metadata", artifactTokenizerMetadata);
            }
            if (hasInstallLock()) {
                value.put("install_lock", installLock);
                String tokenizerLockStatus = FeatureManifestSupport.tokenizerInstallLockStatus(this);
                if (!"not_applicable".equals(tokenizerLockStatus)) {
                    value.put("tokenizer_lock_status", tokenizerLockStatus);
                }
            }
            if (installLockWarnings != null && !installLockWarnings.isEmpty()) {
                value.put("install_lock_warnings", installLockWarnings);
            }
            if (error != null && !error.isBlank()) {
                value.put("error", error);
            }
            return value;
        }
    }

    public static record FeaturePackageReport(
            String path,
            Map<String, Object> manifest,
            String manifestEntryName,
            String artifactEntryName,
            String installFilename,
            long sizeBytes,
            String sha256,
            long artifactSizeBytes,
            String artifactSha256) {
        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("path", path);
            value.put("manifest_entry", manifestEntryName);
            value.put("artifact_entry", artifactEntryName);
            value.put("install_filename", installFilename);
            if (artifactSizeBytes >= 0) {
                value.put("artifact_size_bytes", artifactSizeBytes);
            }
            if (artifactSha256 != null && !artifactSha256.isBlank()) {
                value.put("artifact_sha256", artifactSha256);
            }
            if (sizeBytes >= 0) {
                value.put("size_bytes", sizeBytes);
            }
            if (sha256 != null && !sha256.isBlank()) {
                value.put("sha256", sha256);
            }
            value.put("manifest", manifest == null ? Map.of() : manifest);
            return value;
        }

        public Map<String, Object> toLockMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            Map<String, Object> packageManifest = manifest == null ? Map.of() : manifest;
            value.put("path", path);
            value.put("manifest_entry", manifestEntryName);
            value.put("artifact_entry", artifactEntryName);
            value.put("install_filename", installFilename);
            if (artifactSizeBytes >= 0) {
                value.put("artifact_size_bytes", artifactSizeBytes);
            }
            if (artifactSha256 != null && !artifactSha256.isBlank()) {
                value.put("artifact_sha256", artifactSha256);
            }
            if (sizeBytes >= 0) {
                value.put("size_bytes", sizeBytes);
            }
            if (sha256 != null && !sha256.isBlank()) {
                value.put("sha256", sha256);
            }
            value.put("id", FeatureManifestSupport.manifestValue(packageManifest, "id"));
            value.put("name", FeatureManifestSupport.manifestValue(packageManifest, "name"));
            value.put("version", FeatureManifestSupport.manifestValue(packageManifest, "version"));
            value.put("kind", FeatureManifestSupport.manifestValue(packageManifest, "kind"));
            Object requires = packageManifest.get("requires");
            if (requires instanceof Map<?, ?> rawRequires) {
                Map<String, Object> copied = new LinkedHashMap<>();
                rawRequires.forEach((key, item) -> {
                    if (key != null) {
                        copied.put(String.valueOf(key), item);
                    }
                });
                value.put("requires", copied);
            }
            return value;
        }
    }

    public static final class FeatureInstallSource implements AutoCloseable {
        private final Path sourcePath;
        private final Path jarPath;
        private final FeaturePackageReport packageReport;
        private final Path tempDir;

        public FeatureInstallSource(
                Path sourcePath,
                Path jarPath,
                FeaturePackageReport packageReport,
                Path tempDir) {
            this.sourcePath = sourcePath;
            this.jarPath = jarPath;
            this.packageReport = packageReport;
            this.tempDir = tempDir;
        }

        public Path jarPath() {
            return jarPath;
        }

        public FeaturePackageReport packageReport() {
            return packageReport;
        }

        public String defaultInstalledName() {
            if (packageReport != null && packageReport.installFilename() != null && !packageReport.installFilename().isBlank()) {
                return packageReport.installFilename();
            }
            return sourcePath.getFileName() == null ? sourcePath.toString() : sourcePath.getFileName().toString();
        }

        public String displayJarPath() {
            if (packageReport == null) {
                return jarPath.toString();
            }
            return sourcePath + "!" + packageReport.artifactEntryName();
        }

        @Override
        public void close() throws java.io.IOException {
            FeatureSupport.deleteRecursively(tempDir);
        }
    }

    public static record FeatureDoctorReport(
            List<FeatureRootReport> roots,
            List<FeatureJarReport> jars) {
        public Map<String, Object> toMap() {
            return toMap(false);
        }

        public Map<String, Object> toMap(boolean strict) {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("runtime", FeatureSupport.runtimeCompatibilityContext().toMap());
            value.put("roots", roots.stream().map(FeatureRootReport::toMap).toList());
            value.put("summary", validationSummary(strict).toMap());
            value.put("collisions", collisionReport().toMap());
            value.put("jars", jars.stream().map(jar -> jarWithValidation(jar, strict)).toList());
            return value;
        }

        private Map<String, Object> jarWithValidation(FeatureJarReport jar, boolean strict) {
            Map<String, Object> value = jar.toMap();
            value.put("validation", FeatureValidationService.validateJar(jar, strict).toMap());
            return value;
        }

        public FeatureDoctorSummary validationSummary(boolean strict) {
            int ok = 0;
            int warning = 0;
            int error = 0;
            int pluginInstallCandidates = 0;
            int pluginInstallReady = 0;
            int pluginInstallNotReady = 0;
            int tokenizerLockOk = 0;
            int tokenizerLockMissing = 0;
            int tokenizerLockStale = 0;
            for (FeatureJarReport jar : jars) {
                String status = FeatureValidationService.validateJar(jar, strict).status();
                if ("ok".equals(status)) {
                    ok++;
                } else if ("warning".equals(status)) {
                    warning++;
                } else {
                    error++;
                }
                if (FeatureSupport.modelFamilyOnly(jar)) {
                    pluginInstallCandidates++;
                    if (FeatureSupport.modelFamilyPluginInstallReadinessErrors(jar).isEmpty()) {
                        pluginInstallReady++;
                    } else {
                        pluginInstallNotReady++;
                    }
                }
                String tokenizerLockStatus = FeatureManifestSupport.tokenizerInstallLockStatus(jar);
                if ("ok".equals(tokenizerLockStatus)) {
                    tokenizerLockOk++;
                } else if ("missing".equals(tokenizerLockStatus)) {
                    tokenizerLockMissing++;
                } else if ("stale".equals(tokenizerLockStatus)) {
                    tokenizerLockStale++;
                }
            }
            int collisions = collisionReport().items().size();
            if (collisions > 0) {
                if (strict) {
                    error += collisions;
                } else {
                    warning += collisions;
                }
            }
            int ignoredLegacyPaths = FeatureSupport.runtimeCompatibilityContext().ignoredLegacyExtensionPaths().size();
            if (ignoredLegacyPaths > 0) {
                if (strict) {
                    error += ignoredLegacyPaths;
                } else {
                    warning += ignoredLegacyPaths;
                }
            }
            return new FeatureDoctorSummary(
                    roots.size(),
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

        public FeatureCollisionReport collisionReport() {
            return FeatureInspectionService.detectFeatureCollisions(jars);
        }
    }

    public static record FeatureInstallLockState(
            Map<String, Map<String, Object>> features,
            String error) {
    }

    public static record FeatureBackupRecord(
            String root,
            String sourcePath,
            String path,
            String metadataPath,
            String filename,
            String createdAt,
            String reason,
            Map<String, Object> jar) {
        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("root", root);
            value.put("source_path", sourcePath);
            value.put("path", path);
            value.put("metadata_path", metadataPath);
            value.put("filename", filename);
            value.put("created_at", createdAt);
            value.put("reason", reason);
            value.put("jar", jar);
            return value;
        }
    }

    public static record FeatureBackupReport(
            String root,
            String path,
            String metadataPath,
            String filename,
            String createdAt,
            String reason,
            String sourcePath,
            boolean hasMetadata,
            long sizeBytes,
            String sha256,
            FeatureJarReport jar,
            String error) {
        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("root", root);
            value.put("path", path);
            value.put("metadata_path", metadataPath);
            value.put("filename", filename);
            value.put("created_at", createdAt);
            value.put("reason", reason);
            value.put("source_path", sourcePath);
            value.put("has_metadata", hasMetadata);
            if (sizeBytes >= 0) {
                value.put("size_bytes", sizeBytes);
            }
            if (sha256 != null && !sha256.isBlank()) {
                value.put("sha256", sha256);
            }
            value.put("jar", jar.toMap());
            if (error != null && !error.isBlank()) {
                value.put("error", error);
            }
            return value;
        }
    }

    public static record FeatureBackupSummary(
            int count,
            int filenames,
            long sizeBytes) {
        public static FeatureBackupSummary from(List<FeatureBackupReport> backups) {
            Set<String> filenames = new LinkedHashSet<>();
            long size = 0L;
            for (FeatureBackupReport backup : backups) {
                filenames.add(backup.filename());
                if (backup.sizeBytes() > 0) {
                    size += backup.sizeBytes();
                }
            }
            return new FeatureBackupSummary(backups.size(), filenames.size(), size);
        }

        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("count", count);
            value.put("filenames", filenames);
            value.put("size_bytes", sizeBytes);
            return value;
        }
    }

    public static record FeatureBackupPruneReport(
            boolean dryRun,
            int keep,
            List<FeatureBackupPruneOperation> operations) {
        public FeatureBackupPruneSummary summary() {
            int kept = 0;
            int deleted = 0;
            int wouldDelete = 0;
            int error = 0;
            for (FeatureBackupPruneOperation operation : operations) {
                if ("unchanged".equals(operation.status())) {
                    kept++;
                } else if ("deleted".equals(operation.status())) {
                    deleted++;
                } else if ("would_delete".equals(operation.status())) {
                    wouldDelete++;
                } else if ("error".equals(operation.status())) {
                    error++;
                }
            }
            return new FeatureBackupPruneSummary(operations.size(), kept, deleted, wouldDelete, error);
        }

        public boolean hasErrors() {
            return summary().error() > 0;
        }

        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("dry_run", dryRun);
            value.put("keep", keep);
            value.put("summary", summary().toMap());
            value.put("operations", operations.stream().map(FeatureBackupPruneOperation::toMap).toList());
            return value;
        }
    }

    public static record FeatureBackupPruneSummary(
            int operations,
            int kept,
            int deleted,
            int wouldDelete,
            int error) {
        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("operations", operations);
            value.put("kept", kept);
            value.put("deleted", deleted);
            value.put("would_delete", wouldDelete);
            value.put("error", error);
            return value;
        }
    }

    public static record FeatureBackupPruneOperation(
            String path,
            String metadataPath,
            String filename,
            String action,
            String status,
            String message) {
        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("path", path);
            value.put("metadata_path", metadataPath);
            value.put("filename", filename);
            value.put("action", action);
            value.put("status", status);
            if (message != null && !message.isBlank()) {
                value.put("message", message);
            }
            return value;
        }
    }

    public static record FeatureBackupSelection(
            Path targetPath,
            Path backupPath) {
    }

    public static final class FeatureRepairPlan {
        public final Path root;
        public final Set<Path> jars = new LinkedHashSet<>();
        public boolean fullDirectory;

        public FeatureRepairPlan(Path root) {
            this.root = root;
        }
    }

    public static record FeatureJarMatch(
            FeatureJarReport jar,
            List<String> reasons) {
    }

    public static record FeatureLegacyPruneReport(
            Path sourceRoot,
            Path targetRoot,
            String target,
            boolean dryRun,
            List<FeatureLegacyPruneOperation> operations) {
        public FeatureLegacyPruneSummary summary() {
            int archived = 0;
            int wouldArchive = 0;
            int skipped = 0;
            int error = 0;
            for (FeatureLegacyPruneOperation operation : operations) {
                String status = operation.status();
                if ("archived".equals(status)) {
                    archived++;
                } else if ("would_archive".equals(status)) {
                    wouldArchive++;
                } else if ("skipped".equals(status)) {
                    skipped++;
                } else if ("error".equals(status)) {
                    error++;
                }
            }
            return new FeatureLegacyPruneSummary(operations.size(), archived, wouldArchive, skipped, error);
        }

        public boolean hasErrors() {
            return summary().error() > 0;
        }

        public boolean shouldPrintMigrationStatus() {
            FeatureLegacyPruneSummary summary = summary();
            return summary.wouldArchive() > 0 || summary.error() > 0 || unpairedLegacyJarCount() > 0;
        }

        public int unpairedLegacyJarCount() {
            int count = 0;
            for (FeatureLegacyPruneOperation operation : operations) {
                if ("skipped".equals(operation.status())
                        && "no_preferred_match".equals(operation.action())
                        && operation.hasLegacyJar()) {
                    count++;
                }
            }
            return count;
        }

        public Map<String, Object> toStatusMap() {
            FeatureLegacyPruneSummary summary = summary();
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("source_root", sourceRoot.toString());
            value.put("target_root", targetRoot.toString());
            value.put("runtime_scanned", false);
            value.put("status", migrationStatus());
            value.put("summary", summary.toMap());
            value.put("unpaired_legacy_jars", unpairedLegacyJarCount());
            value.put("next_step", migrationNextStep());
            value.put("operations", operations.stream()
                    .filter(FeatureLegacyPruneOperation::hasLegacyJar)
                    .map(FeatureLegacyPruneOperation::toStatusMap)
                    .toList());
            return value;
        }

        private String migrationStatus() {
            FeatureLegacyPruneSummary summary = summary();
            if (summary.error() > 0) {
                return "needs_attention";
            }
            if (summary.wouldArchive() > 0) {
                return "cleanup_available";
            }
            if (unpairedLegacyJarCount() > 0) {
                return "migration_available";
            }
            return "clean";
        }

        private String migrationNextStep() {
            FeatureLegacyPruneSummary summary = summary();
            if (summary.error() > 0) {
                return "Inspect the legacy migration issue, then rerun aqli extensions migrate --dry-run.";
            }
            if (summary.wouldArchive() > 0) {
                return "aqli extensions finalize-migration --dry-run";
            }
            if (unpairedLegacyJarCount() > 0) {
                return "aqli extensions migrate --dry-run";
            }
            return "";
        }

        public Map<String, Object> toMap() {
            return toMap("prune-legacy");
        }

        public Map<String, Object> toMap(String action) {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("action", action == null || action.isBlank() ? "prune-legacy" : action);
            value.put("source_root", sourceRoot.toString());
            value.put("target_root", targetRoot.toString());
            value.put("target", target == null ? "" : target);
            value.put("dry_run", dryRun);
            value.put("lockfile", FeatureInstallLockService.installLockPath(sourceRoot).toString());
            value.put("summary", summary().toMap());
            value.put("operations", operations.stream().map(FeatureLegacyPruneOperation::toMap).toList());
            return value;
        }
    }

    public static record FeatureLegacyPruneSummary(
            int operations,
            int archived,
            int wouldArchive,
            int skipped,
            int error) {
        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("operations", operations);
            value.put("archived", archived);
            value.put("would_archive", wouldArchive);
            value.put("skipped", skipped);
            value.put("error", error);
            return value;
        }
    }

    public static record FeatureLegacyPruneOperation(
            String source,
            String matched,
            String action,
            String status,
            String message,
            boolean backupCreated,
            boolean wouldBackup,
            FeatureBackupRecord backup,
            FeatureJarReport jar,
            FeatureJarReport matchedJar,
            List<String> matchReasons) {
        static FeatureLegacyPruneOperation archived(
                Path source,
                Path matched,
                boolean dryRun,
                FeatureBackupRecord backup,
                FeatureJarReport jar,
                FeatureJarReport matchedJar,
                List<String> matchReasons) {
            return new FeatureLegacyPruneOperation(
                    source.toString(),
                    matched == null ? "" : matched.toString(),
                    "archive",
                    dryRun ? "would_archive" : "archived",
                    dryRun ? "Legacy jar would be archived because a preferred extension already claims it"
                            : "Legacy jar archived because a preferred extension already claims it",
                    backup != null,
                    dryRun,
                    backup,
                    jar,
                    matchedJar,
                    matchReasons == null ? List.of() : List.copyOf(matchReasons));
        }

        static FeatureLegacyPruneOperation skipped(
                Path source,
                Path matched,
                String action,
                String message,
                FeatureJarReport jar,
                FeatureJarReport matchedJar,
                List<String> matchReasons) {
            return new FeatureLegacyPruneOperation(
                    source.toString(),
                    matched == null ? "" : matched.toString(),
                    action,
                    "skipped",
                    message,
                    false,
                    false,
                    null,
                    jar,
                    matchedJar,
                    matchReasons == null ? List.of() : List.copyOf(matchReasons));
        }

        public static FeatureLegacyPruneOperation error(Path source, Path matched, String action, String message) {
            return error(source, matched, action, message, null);
        }

        static FeatureLegacyPruneOperation error(
                Path source,
                Path matched,
                String action,
                String message,
                FeatureJarReport jar) {
            return new FeatureLegacyPruneOperation(
                    source.toString(),
                    matched == null ? "" : matched.toString(),
                    action,
                    "error",
                    message,
                    false,
                    false,
                    null,
                    jar,
                    null,
                    List.of());
        }

        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("source", source);
            value.put("matched", matched);
            value.put("action", action);
            value.put("status", status);
            if (message != null && !message.isBlank()) {
                value.put("message", message);
            }
            value.put("backup_created", backupCreated);
            value.put("would_backup", wouldBackup);
            if (backup != null) {
                value.put("backup", backup.toMap());
            }
            if (jar != null) {
                value.put("jar", jar.toMap());
            }
            if (matchedJar != null) {
                value.put("matched_jar", matchedJar.toMap());
            }
            if (matchReasons != null && !matchReasons.isEmpty()) {
                value.put("match_reasons", matchReasons);
            }
            return value;
        }

        public boolean hasLegacyJar() {
            return jar != null || "would_archive".equals(status) || "archived".equals(status)
                    || "no_preferred_match".equals(action) || "unreadable".equals(action);
        }

        public Map<String, Object> toStatusMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("source", source);
            value.put("matched", matched);
            value.put("action", action);
            value.put("status", status);
            if (message != null && !message.isBlank()) {
                value.put("message", message);
            }
            if (matchReasons != null && !matchReasons.isEmpty()) {
                value.put("match_reasons", matchReasons);
            }
            return value;
        }
    }

    public static record FeatureMigrationReport(
            Path sourceRoot,
            Path targetRoot,
            boolean force,
            boolean dryRun,
            List<FeatureMigrationOperation> operations) {
        public FeatureMigrationSummary summary() {
            int copied = 0;
            int replaced = 0;
            int unchanged = 0;
            int skipped = 0;
            int error = 0;
            for (FeatureMigrationOperation operation : operations) {
                String status = operation.status();
                if ("copied".equals(status) || "would_copy".equals(status)) {
                    copied++;
                } else if ("replaced".equals(status) || "would_replace".equals(status)) {
                    replaced++;
                } else if ("unchanged".equals(status)) {
                    unchanged++;
                } else if ("skipped".equals(status)) {
                    skipped++;
                } else if ("error".equals(status)) {
                    error++;
                }
            }
            return new FeatureMigrationSummary(operations.size(), copied, replaced, unchanged, skipped, error);
        }

        public boolean hasErrors() {
            return summary().error() > 0;
        }

        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("action", "migrate");
            value.put("source_root", sourceRoot.toString());
            value.put("target_root", targetRoot.toString());
            value.put("force", force);
            value.put("dry_run", dryRun);
            value.put("lockfile", FeatureInstallLockService.installLockPath(targetRoot).toString());
            value.put("summary", summary().toMap());
            value.put("operations", operations.stream().map(FeatureMigrationOperation::toMap).toList());
            return value;
        }
    }

    public static record FeatureMigrationSummary(
            int operations,
            int copied,
            int replaced,
            int unchanged,
            int skipped,
            int error) {
        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("operations", operations);
            value.put("copied", copied);
            value.put("replaced", replaced);
            value.put("unchanged", unchanged);
            value.put("skipped", skipped);
            value.put("error", error);
            return value;
        }
    }

    public static record FeatureMigrationOperation(
            String source,
            String target,
            String action,
            String status,
            String message,
            boolean backupCreated,
            boolean wouldBackup,
            FeatureBackupRecord backup,
            FeatureJarReport jar) {
        static FeatureMigrationOperation copied(
                Path source,
                Path target,
                boolean replaced,
                boolean dryRun,
                FeatureBackupRecord backup,
                boolean wouldBackup,
                String message,
                FeatureJarReport jar) {
            String action = replaced ? "replace" : "copy";
            String status;
            if (dryRun) {
                status = replaced ? "would_replace" : "would_copy";
            } else {
                status = replaced ? "replaced" : "copied";
            }
            String resolvedMessage = message == null || message.isBlank()
                    ? (replaced ? "Target jar replaced" : "Extension jar copied")
                    : message;
            return new FeatureMigrationOperation(
                    source.toString(),
                    target.toString(),
                    action,
                    status,
                    resolvedMessage,
                    backup != null,
                    wouldBackup,
                    backup,
                    jar);
        }

        static FeatureMigrationOperation unchanged(
                Path source,
                Path target,
                boolean dryRun,
                String message,
                FeatureJarReport jar) {
            return new FeatureMigrationOperation(
                    source.toString(),
                    target.toString(),
                    "keep",
                    "unchanged",
                    message,
                    false,
                    false,
                    null,
                    jar);
        }

        public static FeatureMigrationOperation skipped(Path source, Path target, String action, String message) {
            return skipped(source, target, action, message, null);
        }

        static FeatureMigrationOperation skipped(
                Path source,
                Path target,
                String action,
                String message,
                FeatureJarReport jar) {
            return new FeatureMigrationOperation(
                    source.toString(),
                    target.toString(),
                    action,
                    "skipped",
                    message,
                    false,
                    false,
                    null,
                    jar);
        }

        public static FeatureMigrationOperation error(Path source, Path target, String action, String message) {
            return error(source, target, action, message, null);
        }

        static FeatureMigrationOperation error(
                Path source,
                Path target,
                String action,
                String message,
                FeatureJarReport jar) {
            return new FeatureMigrationOperation(
                    source.toString(),
                    target.toString(),
                    action,
                    "error",
                    message,
                    false,
                    false,
                    null,
                    jar);
        }

        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("source", source);
            value.put("target", target);
            value.put("action", action);
            value.put("status", status);
            if (message != null && !message.isBlank()) {
                value.put("message", message);
            }
            value.put("backup_created", backupCreated);
            value.put("would_backup", wouldBackup);
            if (backup != null) {
                value.put("backup", backup.toMap());
            }
            if (jar != null) {
                value.put("jar", jar.toMap());
            }
            return value;
        }
    }

    public static record FeatureRepairReport(
            boolean dryRun,
            List<FeatureRepairOperation> operations) {
        public FeatureRepairSummary summary() {
            int changed = 0;
            int unchanged = 0;
            int skipped = 0;
            int error = 0;
            for (FeatureRepairOperation operation : operations) {
                String status = operation.status();
                if ("changed".equals(status) || "would_change".equals(status)) {
                    changed++;
                } else if ("unchanged".equals(status)) {
                    unchanged++;
                } else if ("skipped".equals(status)) {
                    skipped++;
                } else if ("error".equals(status)) {
                    error++;
                }
            }
            return new FeatureRepairSummary(operations.size(), changed, unchanged, skipped, error);
        }

        public boolean hasErrors() {
            return summary().error() > 0;
        }

        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("dry_run", dryRun);
            value.put("summary", summary().toMap());
            value.put("operations", operations.stream().map(FeatureRepairOperation::toMap).toList());
            return value;
        }
    }

    public static record FeatureRepairSummary(
            int operations,
            int changed,
            int unchanged,
            int skipped,
            int error) {
        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("operations", operations);
            value.put("changed", changed);
            value.put("unchanged", unchanged);
            value.put("skipped", skipped);
            value.put("error", error);
            return value;
        }
    }

    public static record FeatureRepairOperation(
            String root,
            String path,
            String action,
            String status,
            String message) {
        public static FeatureRepairOperation error(Path root, Path path, String action, String message) {
            return new FeatureRepairOperation(root.toString(), path.toString(), action, "error", message);
        }

        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("root", root);
            value.put("path", path);
            value.put("action", action);
            value.put("status", status);
            if (message != null && !message.isBlank()) {
                value.put("message", message);
            }
            return value;
        }
    }

    public static record FeatureCollisionReport(
            List<FeatureCollisionItem> items) {
        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("count", items.size());
            value.put("status", items.isEmpty() ? "ok" : "warning");
            value.put("items", items.stream().map(FeatureCollisionItem::toMap).toList());
            return value;
        }
    }

    public static record FeatureCollisionItem(
            String kind,
            String value,
            List<FeatureCollisionClaim> claims) {
        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("kind", kind);
            value.put("value", value());
            value.put("severity", "warning");
            value.put("claims", claims.stream().map(FeatureCollisionClaim::toMap).toList());
            return value;
        }
    }

    public static record FeatureCollisionClaim(
            String path,
            String source) {
        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("path", path);
            value.put("source", source);
            return value;
        }
    }

    public static record FeatureDoctorSummary(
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
        public int exitCode() {
            return error == 0 ? 0 : 1;
        }

        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("roots", roots);
            value.put("jars", jars);
            value.put("ok", ok);
            value.put("warning", warning);
            value.put("error", error);
            value.put("collisions", collisions);
            value.put("ignored_legacy_paths", ignoredLegacyPaths);
            value.put("plugin_install_candidates", pluginInstallCandidates);
            value.put("plugin_install_ready", pluginInstallReady);
            value.put("plugin_install_not_ready", pluginInstallNotReady);
            value.put("tokenizer_lock_ok", tokenizerLockOk);
            value.put("tokenizer_lock_missing", tokenizerLockMissing);
            value.put("tokenizer_lock_stale", tokenizerLockStale);
            return value;
        }
    }

    public static record FeatureRuntimeContext(
            String aqliVersion,
            String javaVersion,
            boolean nativeImage,
            boolean dynamicExtensionLoading,
            List<String> ignoredLegacyExtensionPaths) {
        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("aqli_version", aqliVersion);
            value.put("java_version", javaVersion);
            value.put("native_image", nativeImage);
            value.put("dynamic_extension_loading", dynamicExtensionLoading);
            value.put("extension_loading_mode", dynamicExtensionLoading ? "jvm-dynamic" : "aot-only");
            value.put("ignored_legacy_extension_paths",
                    ignoredLegacyExtensionPaths == null ? List.of() : ignoredLegacyExtensionPaths);
            return value;
        }
    }

    public static record VersionRequirementCheck(
            boolean compatible,
            boolean understood) {
    }

    public static record SimpleVersion(
            int major,
            int minor,
            int patch,
            boolean parsed) implements Comparable<SimpleVersion> {
        public static SimpleVersion parse(String value) {
            List<String> parts = FeatureSupport.versionCore(value);
            if (parts.isEmpty()) {
                return new SimpleVersion(0, 0, 0, false);
            }
            int major = parseVersionPart(parts, 0);
            int minor = parseVersionPart(parts, 1);
            int patch = parseVersionPart(parts, 2);
            boolean parsed = major >= 0
                    && (parts.size() < 2 || minor >= 0)
                    && (parts.size() < 3 || patch >= 0);
            return new SimpleVersion(
                    Math.max(major, 0),
                    Math.max(minor, 0),
                    Math.max(patch, 0),
                    parsed);
        }

        private static int parseVersionPart(List<String> parts, int index) {
            if (index >= parts.size()) {
                return 0;
            }
            String value = parts.get(index);
            if (!value.matches("\\d+")) {
                return -1;
            }
            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException e) {
                return -1;
            }
        }

        @Override
        public int compareTo(SimpleVersion other) {
            int majorCompare = Integer.compare(major, other.major);
            if (majorCompare != 0) {
                return majorCompare;
            }
            int minorCompare = Integer.compare(minor, other.minor);
            if (minorCompare != 0) {
                return minorCompare;
            }
            return Integer.compare(patch, other.patch);
        }
    }

    public static record ServiceEntry(
            boolean present,
            List<String> providers) {
    }

    public static record ManifestEntry(
            Map<String, Object> manifest,
            String entryName,
            String error) {
        public boolean hasEntry() {
            return (entryName != null && !entryName.isBlank())
                    || (error != null && !error.isBlank())
                    || (manifest != null && !manifest.isEmpty());
        }
    }

    public static record FeatureJarValidation(
            boolean valid,
            String status,
            List<String> warnings,
            List<String> errors) {
        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("valid", valid);
            value.put("status", status);
            value.put("warnings", warnings);
            value.put("errors", errors);
            return value;
        }
    }
}
