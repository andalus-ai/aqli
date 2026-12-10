package tech.kayys.aqli.cli.commands.features;

import java.nio.file.InvalidPathException;
import java.nio.file.StandardOpenOption;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static tech.kayys.aqli.cli.commands.features.FeatureModels.*;

/**
 * Manages extension install lockfiles, validation warnings, and lock repair.
 */
public final class FeatureInstallLockService {

    private FeatureInstallLockService() {
    }

    public static FeatureRepairReport repairInstallLocks(List<Path> roots, boolean dryRun) {
        Map<Path, FeatureRepairPlan> plans = new LinkedHashMap<>();
        List<FeatureRepairOperation> operations = new ArrayList<>();
        for (Path root : roots) {
            Path normalizedRoot = FeatureSupport.normalize(root);
            if (Files.isRegularFile(normalizedRoot) && FeatureSupport.isJar(normalizedRoot)) {
                Path parent = normalizedRoot.getParent();
                Path featureDir = parent == null ? FeatureSupport.normalize(Path.of(".")) : FeatureSupport.normalize(parent);
                plans.computeIfAbsent(featureDir, FeatureRepairPlan::new).jars.add(normalizedRoot);
            } else if (Files.isDirectory(normalizedRoot)) {
                FeatureRepairPlan plan = plans.computeIfAbsent(normalizedRoot, FeatureRepairPlan::new);
                plan.fullDirectory = true;
                try (var stream = Files.list(normalizedRoot)) {
                    stream.filter(path -> Files.isRegularFile(path) && FeatureSupport.isJar(path))
                            .map(FeatureSupport::normalize)
                            .sorted()
                            .forEach(plan.jars::add);
                } catch (Exception e) {
                    operations.add(FeatureRepairOperation.error(normalizedRoot, normalizedRoot,
                            "scan_failed", "Failed to scan extension directory: " + e.getMessage()));
                }
            } else {
                operations.add(new FeatureRepairOperation(
                        normalizedRoot.toString(),
                        normalizedRoot.toString(),
                        "skip_root",
                        "skipped",
                        "Extension root is not a readable jar or directory"));
            }
        }

        for (FeatureRepairPlan plan : plans.values()) {
            operations.addAll(repairInstallLockPlan(plan, dryRun));
        }
        return new FeatureRepairReport(dryRun, operations);
    }

    public static List<FeatureRepairOperation> repairInstallLockPlan(FeatureRepairPlan plan, boolean dryRun) {
        List<FeatureRepairOperation> operations = new ArrayList<>();
        FeatureInstallLockState state = readInstallLock(plan.root);
        Map<String, Map<String, Object>> repaired = new LinkedHashMap<>(state.features());
        Set<String> seenJars = new LinkedHashSet<>();
        boolean changed = false;
        if (state.error() != null && !state.error().isBlank()) {
            changed = true;
            operations.add(new FeatureRepairOperation(
                    plan.root.toString(),
                    installLockPath(plan.root).toString(),
                    "lock_recreate",
                    dryRun ? "would_change" : "changed",
                    state.error()));
        }

        for (Path jar : plan.jars.stream().sorted().toList()) {
            String filename = jar.getFileName() == null ? jar.toString() : jar.getFileName().toString();
            seenJars.add(filename);
            FeatureJarReport report = FeatureInspectionService.inspectJar(jar);
            if (report.error() != null && !report.error().isBlank()) {
                operations.add(new FeatureRepairOperation(
                        plan.root.toString(),
                        jar.toString(),
                        "skip_unreadable",
                        "skipped",
                        "Extension jar is not readable: " + report.error()));
                continue;
            }
            Map<String, Object> current = installLockEntry(jar, report);
            Map<String, Object> previous = repaired.get(filename);
            if (previous == null || previous.isEmpty()) {
                repaired.put(filename, current);
                changed = true;
                operations.add(new FeatureRepairOperation(
                        plan.root.toString(),
                        jar.toString(),
                        "lock_add",
                        dryRun ? "would_change" : "changed",
                        "Extension jar was not tracked in install lock"));
            } else if (!sameInstallLockEntry(previous, current)) {
                Map<String, Object> next = repairedInstallLockEntry(jar, previous, current);
                repaired.put(filename, next);
                changed = true;
                boolean tokenizerOnly = sameInstallLockEntryExceptTokenizerMetadata(previous, current);
                operations.add(new FeatureRepairOperation(
                        plan.root.toString(),
                        jar.toString(),
                        tokenizerOnly ? "lock_refresh_tokenizer_metadata" : "lock_refresh",
                        dryRun ? "would_change" : "changed",
                        tokenizerOnly
                                ? "Extension jar tokenizer metadata was missing or stale in install lock"
                                : "Extension jar metadata differs from install lock"));
            } else {
                Map<String, Object> next = repairedInstallLockEntry(jar, previous, previous);
                if (!previous.equals(next)) {
                    repaired.put(filename, next);
                    changed = true;
                    operations.add(new FeatureRepairOperation(
                            plan.root.toString(),
                            jar.toString(),
                            "lock_enrich_package",
                            dryRun ? "would_change" : "changed",
                            "Extension install lock source package provenance was enriched"));
                } else {
                    operations.add(new FeatureRepairOperation(
                            plan.root.toString(),
                            jar.toString(),
                            "lock_keep",
                            "unchanged",
                            "Extension jar already matches install lock"));
                }
            }
        }

        if (plan.fullDirectory) {
            for (String filename : new ArrayList<>(repaired.keySet())) {
                if (!seenJars.contains(filename)) {
                    repaired.remove(filename);
                    changed = true;
                    operations.add(new FeatureRepairOperation(
                            plan.root.toString(),
                            FeatureSupport.normalize(plan.root.resolve(filename)).toString(),
                            "lock_remove_stale",
                            dryRun ? "would_change" : "changed",
                            "Install lock referenced a jar that is no longer present"));
                }
            }
        }

        if (changed && !dryRun) {
            try {
                writeInstallLock(plan.root, repaired);
            } catch (Exception e) {
                operations.add(FeatureRepairOperation.error(plan.root, installLockPath(plan.root),
                        "write_failed", "Failed to write install lock: " + e.getMessage()));
            }
        }
        return operations;
    }

    public static Map<String, Object> repairedInstallLockEntry(
            Path jarPath,
            Map<String, Object> previous,
            Map<String, Object> base) {
        Map<String, Object> next = new LinkedHashMap<>(base == null ? Map.of() : base);
        if (previous == null || !(previous.get("source_package") instanceof Map<?, ?> rawPackage)) {
            return next;
        }
        Map<String, Object> sourcePackage = enrichSourcePackageLock(rawPackage);
        if (sourcePackage.isEmpty()) {
            return next;
        }
        String currentJarHash = FeatureSupport.stringValue(next.get("sha256"));
        String previousJarHash = FeatureSupport.stringValue(previous.get("sha256"));
        String packageArtifactHash = FeatureSupport.stringValue(sourcePackage.get("artifact_sha256"));
        boolean sameJar = !currentJarHash.isBlank() && currentJarHash.equalsIgnoreCase(previousJarHash);
        boolean packageMatchesJar = !currentJarHash.isBlank()
                && !packageArtifactHash.isBlank()
                && currentJarHash.equalsIgnoreCase(packageArtifactHash);
        if (sameJar || packageMatchesJar) {
            next.put("source_package", sourcePackage);
        }
        return next;
    }

    public static Map<String, Object> enrichSourcePackageLock(Map<?, ?> rawPackage) {
        Map<String, Object> sourcePackage = FeatureSupport.objectMap(rawPackage);
        String packagePathText = FeatureSupport.stringValue(sourcePackage.get("path"));
        if (packagePathText.isBlank()) {
            return sourcePackage;
        }
        Path packagePath;
        try {
            packagePath = FeatureSupport.normalize(Path.of(packagePathText));
        } catch (InvalidPathException e) {
            return sourcePackage;
        }
        if (!Files.isRegularFile(packagePath)) {
            return sourcePackage;
        }
        putIfMissing(sourcePackage, "size_bytes", () -> Files.size(packagePath));
        putIfMissing(sourcePackage, "sha256", () -> FeatureSupport.sha256(packagePath));

        try (ZipFile zip = new ZipFile(packagePath.toFile())) {
            ZipEntry manifestEntry = sourcePackageManifestEntry(zip, sourcePackage);
            if (manifestEntry == null) {
                return sourcePackage;
            }
            putIfMissing(sourcePackage, "manifest_entry", manifestEntry::getName);
            Map<String, Object> packageManifest = FeatureInspectionService.readZipJsonObject(zip, manifestEntry);
            putManifestIfMissing(sourcePackage, packageManifest, "id");
            putManifestIfMissing(sourcePackage, packageManifest, "name");
            putManifestIfMissing(sourcePackage, packageManifest, "version");
            putManifestIfMissing(sourcePackage, packageManifest, "kind");
            if (!sourcePackage.containsKey("requires") && packageManifest.get("requires") instanceof Map<?, ?> rawRequires) {
                sourcePackage.put("requires", FeatureSupport.objectMap(rawRequires));
            }
            ZipEntry artifactEntry = sourcePackageArtifactEntry(zip, manifestEntry, packageManifest, sourcePackage);
            if (artifactEntry != null) {
                putIfMissing(sourcePackage, "artifact_entry", artifactEntry::getName);
                putIfMissing(sourcePackage, "artifact_size_bytes", artifactEntry::getSize);
                putIfMissing(sourcePackage, "artifact_sha256", () -> FeatureSupport.sha256(zip, artifactEntry));
            }
        } catch (Exception ignored) {
            return sourcePackage;
        }
        return sourcePackage;
    }

    public static ZipEntry sourcePackageManifestEntry(ZipFile zip, Map<String, Object> sourcePackage) {
        String entryName = FeatureSupport.stringValue(sourcePackage.get("manifest_entry"));
        if (!entryName.isBlank()) {
            ZipEntry entry = zip.getEntry(entryName);
            if (entry != null && !entry.isDirectory()) {
                return entry;
            }
        }
        try {
            return FeatureInspectionService.findPackageManifestEntry(zip);
        } catch (Exception ignored) {
            return null;
        }
    }

    public static ZipEntry sourcePackageArtifactEntry(
            ZipFile zip,
            ZipEntry manifestEntry,
            Map<String, Object> packageManifest,
            Map<String, Object> sourcePackage) {
        String entryName = FeatureSupport.stringValue(sourcePackage.get("artifact_entry"));
        if (!entryName.isBlank()) {
            ZipEntry entry = zip.getEntry(entryName);
            if (entry != null && !entry.isDirectory()) {
                return entry;
            }
        }
        try {
            ZipEntry entry = zip.getEntry(FeatureInspectionService.safeZipEntryName(
                    FeatureInspectionService.zipEntryRoot(manifestEntry.getName()),
                    FeatureInspectionService.packageJarArtifactPath(packageManifest)));
            return entry == null || entry.isDirectory() ? null : entry;
        } catch (Exception ignored) {
            return null;
        }
    }

    public static void putManifestIfMissing(
            Map<String, Object> target,
            Map<String, Object> manifest,
            String key) {
        String value = FeatureManifestSupport.manifestValue(manifest, key);
        if (!value.isBlank() && !target.containsKey(key)) {
            target.put(key, value);
        }
    }

    public static void putIfMissing(
            Map<String, Object> target,
            String key,
            FeatureSupport.CheckedSupplier<?> supplier) {
        if (target.containsKey(key)) {
            return;
        }
        try {
            Object value = supplier.get();
            if (value != null) {
                target.put(key, value);
            }
        } catch (Exception ignored) {
            // Repair should not fail just because optional provenance could not be enriched.
        }
    }

    public static boolean sameInstallLockEntry(Map<String, Object> previous, Map<String, Object> current) {
        if (previous == null || current == null) {
            return false;
        }
        return FeatureSupport.stringValue(previous.get("sha256")).equalsIgnoreCase(FeatureSupport.stringValue(current.get("sha256")))
                && FeatureSupport.longValue(previous.get("size_bytes"), -1L) == FeatureSupport.longValue(current.get("size_bytes"), -2L)
                && FeatureSupport.stringValue(previous.get("path")).equals(FeatureSupport.stringValue(current.get("path")))
                && FeatureManifestSupport.manifestStringList(previous.get("providers")).equals(FeatureManifestSupport.manifestStringList(current.get("providers")))
                && FeatureManifestSupport.manifestStringList(previous.get("adapter_providers")).equals(FeatureManifestSupport.manifestStringList(current.get("adapter_providers")))
                && FeatureManifestSupport.manifestStringList(previous.get("model_family_providers")).equals(FeatureManifestSupport.manifestStringList(current.get("model_family_providers")))
                && FeatureManifestSupport.manifestStringList(previous.get("aqli_plugin_providers")).equals(FeatureManifestSupport.manifestStringList(current.get("aqli_plugin_providers")))
                && FeatureSupport.stringValue(previous.get("plugin_id")).equals(FeatureSupport.stringValue(current.get("plugin_id")))
                && FeatureSupport.stringValue(previous.get("plugin_name")).equals(FeatureSupport.stringValue(current.get("plugin_name")))
                && FeatureSupport.stringValue(previous.get("plugin_version")).equals(FeatureSupport.stringValue(current.get("plugin_version")))
                && FeatureSupport.stringValue(previous.get("plugin_main_class")).equals(FeatureSupport.stringValue(current.get("plugin_main_class")))
                && FeatureSupport.stringValue(previous.get("plugin_tokenizer_kind")).equals(FeatureSupport.stringValue(current.get("plugin_tokenizer_kind")))
                && FeatureManifestSupport.manifestStringList(previous.get("plugin_tokenizer_kinds")).equals(FeatureManifestSupport.manifestStringList(current.get("plugin_tokenizer_kinds")))
                && FeatureSupport.stringValue(previous.get("plugin_tokenizer_metadata_status")).equals(FeatureSupport.stringValue(current.get("plugin_tokenizer_metadata_status")))
                && FeatureSupport.stringValue(previous.get("plugin_tokenizer_metadata_pending_reason")).equals(FeatureSupport.stringValue(current.get("plugin_tokenizer_metadata_pending_reason")))
                && FeatureSupport.stringValue(previous.get("feature_id")).equals(FeatureSupport.stringValue(current.get("feature_id")))
                && FeatureSupport.stringValue(previous.get("feature_name")).equals(FeatureSupport.stringValue(current.get("feature_name")))
                && FeatureSupport.stringValue(previous.get("feature_version")).equals(FeatureSupport.stringValue(current.get("feature_version")))
                && FeatureManifestSupport.manifestStringList(previous.get("pipelines")).equals(FeatureManifestSupport.manifestStringList(current.get("pipelines")))
                && FeatureManifestSupport.manifestStringList(previous.get("model_family_ids")).equals(FeatureManifestSupport.manifestStringList(current.get("model_family_ids")))
                && FeatureManifestSupport.manifestStringList(previous.get("model_family_tokenizer_kinds")).equals(FeatureManifestSupport.manifestStringList(current.get("model_family_tokenizer_kinds")))
                && FeatureManifestSupport.manifestStringList(previous.get("model_family_tokenizer_metadata_statuses")).equals(FeatureManifestSupport.manifestStringList(current.get("model_family_tokenizer_metadata_statuses")))
                && FeatureSupport.objectMap(previous.get("model_family_tokenizer_metadata_pending_reasons")).equals(FeatureSupport.objectMap(current.get("model_family_tokenizer_metadata_pending_reasons")))
                && FeatureSupport.stringValue(previous.get("tokenizer_kind")).equals(FeatureSupport.stringValue(current.get("tokenizer_kind")))
                && FeatureManifestSupport.manifestStringList(previous.get("tokenizer_kinds")).equals(FeatureManifestSupport.manifestStringList(current.get("tokenizer_kinds")))
                && FeatureSupport.stringValue(previous.get("tokenizer_metadata_status")).equals(FeatureSupport.stringValue(current.get("tokenizer_metadata_status")))
                && FeatureSupport.stringValue(previous.get("tokenizer_metadata_pending_reason")).equals(FeatureSupport.stringValue(current.get("tokenizer_metadata_pending_reason")))
                && FeatureManifestSupport.manifestStringList(previous.get("capabilities")).equals(FeatureManifestSupport.manifestStringList(current.get("capabilities")))
                && FeatureManifestSupport.manifestStringList(previous.get("capability_kinds")).equals(FeatureManifestSupport.manifestStringList(current.get("capability_kinds")));
    }

    public static boolean sameInstallLockEntryExceptTokenizerMetadata(
            Map<String, Object> previous,
            Map<String, Object> current) {
        if (previous == null || current == null) {
            return false;
        }
        return FeatureSupport.stringValue(previous.get("sha256")).equalsIgnoreCase(FeatureSupport.stringValue(current.get("sha256")))
                && FeatureSupport.longValue(previous.get("size_bytes"), -1L) == FeatureSupport.longValue(current.get("size_bytes"), -2L)
                && FeatureSupport.stringValue(previous.get("path")).equals(FeatureSupport.stringValue(current.get("path")))
                && FeatureManifestSupport.manifestStringList(previous.get("providers")).equals(FeatureManifestSupport.manifestStringList(current.get("providers")))
                && FeatureManifestSupport.manifestStringList(previous.get("adapter_providers")).equals(FeatureManifestSupport.manifestStringList(current.get("adapter_providers")))
                && FeatureManifestSupport.manifestStringList(previous.get("model_family_providers")).equals(FeatureManifestSupport.manifestStringList(current.get("model_family_providers")))
                && FeatureManifestSupport.manifestStringList(previous.get("aqli_plugin_providers")).equals(FeatureManifestSupport.manifestStringList(current.get("aqli_plugin_providers")))
                && FeatureSupport.stringValue(previous.get("plugin_id")).equals(FeatureSupport.stringValue(current.get("plugin_id")))
                && FeatureSupport.stringValue(previous.get("plugin_name")).equals(FeatureSupport.stringValue(current.get("plugin_name")))
                && FeatureSupport.stringValue(previous.get("plugin_version")).equals(FeatureSupport.stringValue(current.get("plugin_version")))
                && FeatureSupport.stringValue(previous.get("plugin_main_class")).equals(FeatureSupport.stringValue(current.get("plugin_main_class")))
                && FeatureSupport.stringValue(previous.get("feature_id")).equals(FeatureSupport.stringValue(current.get("feature_id")))
                && FeatureSupport.stringValue(previous.get("feature_name")).equals(FeatureSupport.stringValue(current.get("feature_name")))
                && FeatureSupport.stringValue(previous.get("feature_version")).equals(FeatureSupport.stringValue(current.get("feature_version")))
                && FeatureManifestSupport.manifestStringList(previous.get("pipelines")).equals(FeatureManifestSupport.manifestStringList(current.get("pipelines")))
                && FeatureManifestSupport.manifestStringList(previous.get("model_family_ids")).equals(FeatureManifestSupport.manifestStringList(current.get("model_family_ids")))
                && FeatureManifestSupport.manifestStringList(previous.get("capabilities")).equals(FeatureManifestSupport.manifestStringList(current.get("capabilities")))
                && FeatureManifestSupport.manifestStringList(previous.get("capability_kinds")).equals(FeatureManifestSupport.manifestStringList(current.get("capability_kinds")));
    }


    public static Path installLockPath(Path featureDir) {
        Path root = featureDir == null ? Path.of(".") : featureDir;
        return FeatureSupport.normalize(root.resolve(FeatureConstants.INSTALL_LOCKFILE));
    }

    public static Path legacyInstallLockPath(Path featureDir) {
        Path root = featureDir == null ? Path.of(".") : featureDir;
        return FeatureSupport.normalize(root.resolve(FeatureConstants.LEGACY_INSTALL_LOCKFILE));
    }

    public static Path installLockReadPath(Path featureDir) {
        Path preferred = installLockPath(featureDir);
        if (Files.isRegularFile(preferred)) {
            return preferred;
        }
        Path legacy = legacyInstallLockPath(featureDir);
        if (Files.isRegularFile(legacy)) {
            return legacy;
        }
        return preferred;
    }

    public static FeatureInstallLockState readInstallLock(Path featureDir) {
        if (featureDir == null) {
            return new FeatureInstallLockState(Map.of(), "");
        }
        Path lockfile = installLockReadPath(featureDir);
        if (!Files.isRegularFile(lockfile)) {
            return new FeatureInstallLockState(Map.of(), "");
        }
        try (var input = Files.newInputStream(lockfile)) {
            @SuppressWarnings("unchecked")
            Map<String, Object> root = new ObjectMapper().readValue(input, Map.class);
            Object rawFeatures = root == null ? null : FeatureSupport.firstNonNull(root.get("extensions"), root.get("features"));
            if (!(rawFeatures instanceof Map<?, ?> rawMap)) {
                return new FeatureInstallLockState(Map.of(), "Extension install lock has no 'extensions' object: " + lockfile);
            }
            Map<String, Map<String, Object>> features = new LinkedHashMap<>();
            rawMap.forEach((key, value) -> {
                if (key != null && value instanceof Map<?, ?> rawEntry) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    rawEntry.forEach((entryKey, entryValue) -> {
                        if (entryKey != null) {
                            entry.put(String.valueOf(entryKey), entryValue);
                        }
                    });
                    features.put(String.valueOf(key), entry);
                }
            });
            return new FeatureInstallLockState(Map.copyOf(features), "");
        } catch (Exception e) {
            return new FeatureInstallLockState(Map.of(), "Extension install lock is not readable: " + e.getMessage());
        }
    }

    public static FeatureJarReport applyInstallLock(
            Path featureDir,
            FeatureJarReport report,
            FeatureInstallLockState lockState) {
        if (report == null || featureDir == null || lockState == null) {
            return report;
        }
        Path jarPath = FeatureSupport.normalize(Path.of(report.path()));
        Path name = jarPath.getFileName();
        List<String> warnings = new ArrayList<>();
        if (lockState.error() != null && !lockState.error().isBlank()) {
            warnings.add(lockState.error());
        }
        Map<String, Object> entry = name == null ? null : lockState.features().get(name.toString());
        if (entry == null || entry.isEmpty()) {
            return report.withInstallLock(Map.of(), warnings);
        }
        String expectedHash = String.valueOf(entry.getOrDefault("sha256", "")).trim();
        if (!expectedHash.isBlank()) {
            try {
                String actualHash = FeatureSupport.sha256(jarPath);
                if (!expectedHash.equalsIgnoreCase(actualHash)) {
                    warnings.add("Extension jar checksum differs from install lock: expected "
                            + FeatureSupport.shortHash(expectedHash) + ", actual " + FeatureSupport.shortHash(actualHash));
                }
            } catch (Exception e) {
                warnings.add("Extension jar checksum could not be verified: " + e.getMessage());
            }
        }
        long expectedSize = FeatureSupport.longValue(entry.get("size_bytes"), -1L);
        if (expectedSize >= 0) {
            try {
                long actualSize = Files.size(jarPath);
                if (expectedSize != actualSize) {
                    warnings.add("Extension jar size differs from install lock: expected "
                            + expectedSize + " bytes, actual " + actualSize + " bytes");
                }
            } catch (Exception e) {
                warnings.add("Extension jar size could not be verified: " + e.getMessage());
            }
        }
        String lockedPath = String.valueOf(entry.getOrDefault("path", "")).trim();
        if (!lockedPath.isBlank()) {
            try {
                Path expectedPath = FeatureSupport.normalize(Path.of(lockedPath));
                if (!expectedPath.equals(jarPath)) {
                    warnings.add("Extension jar path differs from install lock: expected "
                            + expectedPath + ", actual " + jarPath);
                }
            } catch (InvalidPathException e) {
                warnings.add("Extension install lock path is invalid: " + lockedPath);
            }
        }
        appendSourcePackageWarnings(entry, warnings);
        appendTokenizerInstallLockWarnings(entry, installLockEntry(jarPath, report), warnings);
        return report.withInstallLock(entry, warnings);
    }

    public static void appendTokenizerInstallLockWarnings(
            Map<String, Object> lockEntry,
            Map<String, Object> currentEntry,
            List<String> warnings) {
        if (!FeatureManifestSupport.hasTokenizerMetadata(currentEntry)) {
            return;
        }
        if (!FeatureManifestSupport.hasTokenizerMetadata(lockEntry)) {
            warnings.add("Extension install lock is missing tokenizer metadata; run aqli extensions doctor --repair");
            return;
        }
        if (!FeatureManifestSupport.tokenizerMetadataMatches(lockEntry, currentEntry)) {
            warnings.add("Extension install lock tokenizer metadata differs from jar metadata; run aqli extensions doctor --repair");
        }
    }


    public static void appendSourcePackageWarnings(Map<String, Object> lockEntry, List<String> warnings) {
        if (!(lockEntry.get("source_package") instanceof Map<?, ?> rawPackage)) {
            return;
        }
        String packagePathText = FeatureSupport.stringValue(rawPackage.get("path")).trim();
        if (packagePathText.isBlank()) {
            return;
        }
        Path packagePath;
        try {
            packagePath = FeatureSupport.normalize(Path.of(packagePathText));
        } catch (InvalidPathException e) {
            warnings.add("Extension source package path from install lock is invalid: " + packagePathText);
            return;
        }
        if (!Files.exists(packagePath)) {
            return;
        }
        if (!Files.isRegularFile(packagePath)) {
            warnings.add("Extension source package path from install lock is not a file: " + packagePath);
            return;
        }
        String expectedHash = FeatureSupport.stringValue(rawPackage.get("sha256")).trim();
        if (!expectedHash.isBlank()) {
            try {
                String actualHash = FeatureSupport.sha256(packagePath);
                if (!expectedHash.equalsIgnoreCase(actualHash)) {
                    warnings.add("Extension source package checksum differs from install lock: expected "
                            + FeatureSupport.shortHash(expectedHash) + ", actual " + FeatureSupport.shortHash(actualHash));
                }
            } catch (Exception e) {
                warnings.add("Extension source package checksum could not be verified: " + e.getMessage());
            }
        }
        long expectedSize = FeatureSupport.longValue(rawPackage.get("size_bytes"), -1L);
        if (expectedSize >= 0) {
            try {
                long actualSize = Files.size(packagePath);
                if (expectedSize != actualSize) {
                    warnings.add("Extension source package size differs from install lock: expected "
                            + expectedSize + " bytes, actual " + actualSize + " bytes");
                }
            } catch (Exception e) {
                warnings.add("Extension source package size could not be verified: " + e.getMessage());
            }
        }
        appendSourcePackageArtifactLockWarnings(lockEntry, rawPackage, warnings);
        appendSourcePackageStructureWarnings(packagePath, rawPackage, warnings);
    }

    public static void appendSourcePackageArtifactLockWarnings(
            Map<String, Object> lockEntry,
            Map<?, ?> rawPackage,
            List<String> warnings) {
        String expectedHash = FeatureSupport.stringValue(rawPackage.get("artifact_sha256"));
        String installedHash = FeatureSupport.stringValue(lockEntry.get("sha256"));
        if (!expectedHash.isBlank() && !installedHash.isBlank() && !expectedHash.equalsIgnoreCase(installedHash)) {
            warnings.add("Extension source package artifact checksum differs from installed jar lock: expected "
                    + FeatureSupport.shortHash(expectedHash) + ", installed " + FeatureSupport.shortHash(installedHash));
        }
        long expectedSize = FeatureSupport.longValue(rawPackage.get("artifact_size_bytes"), -1L);
        long installedSize = FeatureSupport.longValue(lockEntry.get("size_bytes"), -1L);
        if (expectedSize >= 0 && installedSize >= 0 && expectedSize != installedSize) {
            warnings.add("Extension source package artifact size differs from installed jar lock: expected "
                    + expectedSize + " bytes, installed " + installedSize + " bytes");
        }
    }

    public static void appendSourcePackageStructureWarnings(
            Path packagePath,
            Map<?, ?> rawPackage,
            List<String> warnings) {
        try (ZipFile zip = new ZipFile(packagePath.toFile())) {
            String expectedManifestEntry = FeatureSupport.stringValue(rawPackage.get("manifest_entry"));
            ZipEntry manifestEntry = null;
            if (!expectedManifestEntry.isBlank()) {
                manifestEntry = zip.getEntry(expectedManifestEntry);
                if (manifestEntry == null || manifestEntry.isDirectory()) {
                    warnings.add("Extension source package descriptor entry is missing: " + expectedManifestEntry);
                    manifestEntry = null;
                }
            }
            if (manifestEntry == null) {
                try {
                    manifestEntry = FeatureInspectionService.findPackageManifestEntry(zip);
                } catch (Exception e) {
                    warnings.add("Extension source package descriptor could not be found: " + e.getMessage());
                    return;
                }
            }

            Map<String, Object> packageManifest;
            try {
                packageManifest = FeatureInspectionService.readZipJsonObject(zip, manifestEntry);
            } catch (Exception e) {
                warnings.add("Extension source package descriptor could not be read: " + e.getMessage());
                return;
            }
            appendSourcePackageManifestWarning(rawPackage, packageManifest, "id", warnings);
            appendSourcePackageManifestWarning(rawPackage, packageManifest, "name", warnings);
            appendSourcePackageManifestWarning(rawPackage, packageManifest, "version", warnings);
            appendSourcePackageManifestWarning(rawPackage, packageManifest, "kind", warnings);
            appendSourcePackageRequiresWarning(rawPackage, packageManifest, warnings);

            String expectedArtifactEntry = FeatureSupport.stringValue(rawPackage.get("artifact_entry"));
            if (!expectedArtifactEntry.isBlank()) {
                ZipEntry artifactEntry = zip.getEntry(expectedArtifactEntry);
                if (artifactEntry == null || artifactEntry.isDirectory()) {
                    warnings.add("Extension source package jar artifact entry is missing: " + expectedArtifactEntry);
                } else {
                    appendSourcePackageArtifactEntryWarnings(zip, artifactEntry, rawPackage, warnings);
                }
            } else {
                try {
                    String inferredEntry = FeatureInspectionService.safeZipEntryName(
                            FeatureInspectionService.zipEntryRoot(manifestEntry.getName()),
                            FeatureInspectionService.packageJarArtifactPath(packageManifest));
                    ZipEntry artifactEntry = zip.getEntry(inferredEntry);
                    if (artifactEntry == null || artifactEntry.isDirectory()) {
                        warnings.add("Extension source package jar artifact entry is missing: " + inferredEntry);
                    } else {
                        appendSourcePackageArtifactEntryWarnings(zip, artifactEntry, rawPackage, warnings);
                    }
                } catch (Exception e) {
                    warnings.add("Extension source package jar artifact could not be inferred: " + e.getMessage());
                }
            }
        } catch (Exception e) {
            warnings.add("Extension source package structure could not be verified: " + e.getMessage());
        }
    }

    public static void appendSourcePackageArtifactEntryWarnings(
            ZipFile zip,
            ZipEntry artifactEntry,
            Map<?, ?> rawPackage,
            List<String> warnings) {
        long expectedSize = FeatureSupport.longValue(rawPackage.get("artifact_size_bytes"), -1L);
        long actualSize = artifactEntry.getSize();
        if (expectedSize >= 0 && actualSize >= 0 && expectedSize != actualSize) {
            warnings.add("Extension source package jar artifact size differs from install lock: expected "
                    + expectedSize + " bytes, actual " + actualSize + " bytes");
        }
        String expectedHash = FeatureSupport.stringValue(rawPackage.get("artifact_sha256"));
        if (!expectedHash.isBlank()) {
            try {
                String actualHash = FeatureSupport.sha256(zip, artifactEntry);
                if (!expectedHash.equalsIgnoreCase(actualHash)) {
                    warnings.add("Extension source package jar artifact checksum differs from install lock: expected "
                            + FeatureSupport.shortHash(expectedHash) + ", actual " + FeatureSupport.shortHash(actualHash));
                }
            } catch (Exception e) {
                warnings.add("Extension source package jar artifact checksum could not be verified: " + e.getMessage());
            }
        }
    }

    public static void appendSourcePackageManifestWarning(
            Map<?, ?> rawPackage,
            Map<String, Object> packageManifest,
            String key,
            List<String> warnings) {
        String expected = FeatureSupport.stringValue(rawPackage.get(key));
        if (expected.isBlank()) {
            return;
        }
        String actual = FeatureManifestSupport.manifestValue(packageManifest, key);
        if (!expected.equals(actual)) {
            warnings.add("Extension source package " + key + " differs from install lock: expected "
                    + expected + ", actual " + FeatureSupport.firstNonBlank(actual, "<blank>"));
        }
    }

    public static void appendSourcePackageRequiresWarning(
            Map<?, ?> rawPackage,
            Map<String, Object> packageManifest,
            List<String> warnings) {
        Map<String, String> expected = FeatureSupport.stringMap(rawPackage.get("requires"));
        if (expected.isEmpty()) {
            return;
        }
        Map<String, String> actual = FeatureSupport.stringMap(packageManifest.get("requires"));
        if (!expected.equals(actual)) {
            warnings.add("Extension source package requires differs from install lock: expected "
                    + expected + ", actual " + actual);
        }
    }


    public static List<FeatureJarReport> missingLockedJars(
            Path featureDir,
            Set<String> seenJars,
            FeatureInstallLockState lockState) {
        if (featureDir == null || lockState == null || lockState.features().isEmpty()) {
            return List.of();
        }
        List<FeatureJarReport> missing = new ArrayList<>();
        for (Map.Entry<String, Map<String, Object>> entry : lockState.features().entrySet()) {
            String filename = entry.getKey();
            if (filename == null || filename.isBlank() || seenJars.contains(filename)) {
                continue;
            }
            Path missingPath = FeatureSupport.normalize(featureDir.resolve(filename));
            missing.add(new FeatureJarReport(
                    missingPath.toString(),
                    false,
                    List.of(),
                    false,
                    List.of(),
                    false,
                    List.of(),
                    false,
                    List.of(),
                    Map.of(),
                    "",
                    null,
                    Map.of(),
                    "",
                    null,
                    Map.of(),
                    entry.getValue(),
                    List.of("Extension install lock references a missing jar: " + filename),
                    "Extension jar referenced by install lock is missing"));
        }
        return missing;
    }

    public static Map<String, Object> writeInstallLockEntry(
            Path featureDir,
            Path jarPath,
            FeatureJarReport report) throws java.io.IOException {
        return writeInstallLockEntry(featureDir, jarPath, report, null);
    }

    public static Map<String, Object> writeInstallLockEntry(
            Path featureDir,
            Path jarPath,
            FeatureJarReport report,
            FeaturePackageReport packageReport) throws java.io.IOException {
        Path rootDir = FeatureSupport.normalize(featureDir);
        Path target = FeatureSupport.normalize(jarPath);
        Files.createDirectories(rootDir);
        FeatureInstallLockState state = readInstallLock(rootDir);
        Map<String, Map<String, Object>> features = new LinkedHashMap<>(state.features());
        String filename = target.getFileName() == null ? target.toString() : target.getFileName().toString();
        Map<String, Object> entry = installLockEntry(target, report, packageReport);
        features.put(filename, entry);
        writeInstallLock(rootDir, features);
        return entry;
    }

    public static void removeInstallLockEntry(Path featureDir, Path jarPath) throws java.io.IOException {
        Path rootDir = FeatureSupport.normalize(featureDir);
        FeatureInstallLockState state = readInstallLock(rootDir);
        if (state.features().isEmpty()) {
            return;
        }
        Map<String, Map<String, Object>> features = new LinkedHashMap<>(state.features());
        Path name = jarPath.getFileName();
        if (name != null) {
            features.remove(name.toString());
        }
        writeInstallLock(rootDir, features);
    }


    public static void writeInstallLock(
            Path featureDir,
            Map<String, Map<String, Object>> features) throws java.io.IOException {
        Map<String, Object> lock = new LinkedHashMap<>();
        lock.put("schema_version", 1);
        lock.put("updated_at", Instant.now().toString());
        lock.put("runtime", FeatureSupport.runtimeCompatibilityContext().toMap());
        lock.put("extensions", features);
        lock.put("features", features);
        Files.createDirectories(featureDir);
        Files.writeString(
                installLockPath(featureDir),
                new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(lock) + System.lineSeparator(),
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING);
    }

    public static Map<String, Object> installLockEntry(Path jarPath, FeatureJarReport report) {
        return installLockEntry(jarPath, report, null);
    }

    public static Map<String, Object> installLockEntry(
            Path jarPath,
            FeatureJarReport report,
            FeaturePackageReport packageReport) {
        return installLockEntry(jarPath, jarPath, report, packageReport);
    }

    public static Map<String, Object> installLockEntry(
            Path jarPath,
            Path digestPath,
            FeatureJarReport report,
            FeaturePackageReport packageReport) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("filename", jarPath.getFileName() == null ? "" : jarPath.getFileName().toString());
        entry.put("path", jarPath.toString());
        entry.put("installed_at", Instant.now().toString());
        entry.put("runtime", FeatureSupport.runtimeCompatibilityContext().toMap());
        try {
            entry.put("sha256", FeatureSupport.sha256(digestPath));
        } catch (Exception e) {
            entry.put("sha256_error", e.getMessage());
        }
        try {
            entry.put("size_bytes", Files.size(digestPath));
        } catch (Exception e) {
            entry.put("size_error", e.getMessage());
        }
        entry.put("providers", report == null ? List.of() : report.providers());
        entry.put("adapter_providers", report == null ? List.of() : report.adapterProviders());
        entry.put("model_family_providers", report == null ? List.of() : report.modelFamilyProviders());
        entry.put("aqli_plugin_providers", report == null ? List.of() : report.aqliPluginProviders());
        Map<String, Object> pluginDescriptor = report == null ? Map.of() : report.pluginDescriptor();
        entry.put("plugin_id", FeatureManifestSupport.manifestValue(pluginDescriptor, "id"));
        entry.put("plugin_name", FeatureManifestSupport.manifestValue(pluginDescriptor, "name"));
        entry.put("plugin_version", FeatureManifestSupport.manifestValue(pluginDescriptor, "version"));
        entry.put("plugin_main_class", FeatureManifestSupport.manifestValue(pluginDescriptor, "mainClass"));
        Map<String, Object> manifest = report == null ? Map.of() : report.manifest();
        entry.put("feature_id", FeatureManifestSupport.manifestValue(manifest, "id"));
        entry.put("feature_name", FeatureManifestSupport.manifestValue(manifest, "name"));
        entry.put("feature_version", FeatureManifestSupport.manifestValue(manifest, "version"));
        entry.put("pipelines", FeatureManifestSupport.manifestPipelineIds(manifest));
        entry.put("capabilities", FeatureManifestSupport.manifestCapabilityIds(manifest));
        entry.put("capability_kinds", FeatureManifestSupport.manifestCapabilityKinds(manifest));
        entry.put("model_family_ids", FeatureManifestSupport.manifestModelFamilyIds(manifest));
        entry.putAll(FeatureManifestSupport.tokenizerArtifactMetadata(pluginDescriptor, manifest));
        if (packageReport != null) {
            entry.put("source_package", packageReport.toLockMap());
        }
        return entry;
    }

}
