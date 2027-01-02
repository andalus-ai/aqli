package tech.kayys.aqli.cli.commands.features;

import tech.kayys.aqli.cli.commands.FeaturesCommand;
import java.nio.file.StandardOpenOption;
import java.nio.file.InvalidPathException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static tech.kayys.aqli.cli.commands.features.FeatureModels.*;

/**
 * Manages extension JAR backups, rollback selection, and backup pruning.
 */
public final class FeatureBackupService {

    private FeatureBackupService() {
    }

    public static FeatureBackupRecord createFeatureBackup(Path featureDir, Path jarPath, String reason) throws java.io.IOException {
        Path rootDir = FeatureSupport.normalize(featureDir);
        Path source = FeatureSupport.normalize(jarPath);
        FeatureSupport.ensureInside(rootDir, source);
        if (!Files.isRegularFile(source)) {
            throw new java.io.IOException("Extension jar not found for backup: " + source);
        }
        String filename = source.getFileName() == null ? source.toString() : source.getFileName().toString();
        Path backupDir = backupDirectory(rootDir, filename);
        Files.createDirectories(backupDir);
        Instant createdAt = Instant.now();
        Path backupPath = uniqueBackupPath(backupDir, backupTimestamp(createdAt), filename);
        Files.copy(source, backupPath);
        FeatureJarReport report = FeatureInspectionService.inspectJar(backupPath);
        Map<String, Object> jar = report.toMap();
        FeatureBackupRecord record = new FeatureBackupRecord(
                rootDir.toString(),
                source.toString(),
                backupPath.toString(),
                backupPath.resolveSibling(backupPath.getFileName().toString() + ".json").toString(),
                filename,
                createdAt.toString(),
                FeatureSupport.firstNonBlank(reason, "backup"),
                jar);
        writeFeatureBackupMetadata(record);
        return record;
    }

    public static void writeFeatureBackupMetadata(FeatureBackupRecord record) throws java.io.IOException {
        Files.writeString(
                FeatureSupport.normalize(Path.of(record.metadataPath())),
                new ObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(record.toMap()) + System.lineSeparator(),
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING);
    }

    public static Path backupDirectory(Path featureDir, String filename) {
        Path rootDir = FeatureSupport.normalize(featureDir);
        Path dir = FeatureSupport.normalize(rootDir.resolve(FeatureConstants.FEATURE_BACKUP_DIR).resolve(filename));
        FeatureSupport.ensureInside(rootDir, dir);
        return dir;
    }

    public static Path uniqueBackupPath(Path backupDir, String timestamp, String filename) {
        Path candidate = FeatureSupport.normalize(backupDir.resolve(timestamp + "--" + filename));
        int counter = 1;
        while (Files.exists(candidate)) {
            candidate = FeatureSupport.normalize(backupDir.resolve(timestamp + "-" + counter + "--" + filename));
            counter++;
        }
        return candidate;
    }

    public static String backupTimestamp(Instant instant) {
        return instant.toString()
                .replace("-", "")
                .replace(":", "")
                .replace(".", "");
    }

    public static Path resolveRollbackTarget(Path root, String rawTarget) throws java.io.IOException {
        String target = rawTarget == null ? "" : rawTarget.trim();
        if (target.isBlank()) {
            throw new IllegalArgumentException("Rollback target is required");
        }
        List<FeatureJarReport> matches = FeatureInspectionService.installedJars(root).stream()
                .map(FeatureInspectionService::inspectJar)
                .filter(report -> FeatureInspectionService.matchesTarget(root, report, target))
                .toList();
        if (matches.size() > 1) {
            String candidates = matches.stream()
                    .map(FeatureJarReport::path)
                    .reduce((left, right) -> left + ", " + right)
                    .orElse("");
            throw new IllegalArgumentException("Multiple extension jars matched; use an exact filename: " + candidates);
        }
        if (matches.size() == 1) {
            Path path = FeatureSupport.normalize(Path.of(matches.get(0).path()));
            FeatureSupport.ensureInside(root, path);
            return path;
        }
        String filename = target;
        try {
            Path targetPath = Path.of(target);
            if (targetPath.isAbsolute()) {
                Path normalized = FeatureSupport.normalize(targetPath);
                FeatureSupport.ensureInside(root, normalized);
                filename = normalized.getFileName() == null ? "" : normalized.getFileName().toString();
            } else if (!targetPath.getFileName().toString().equals(target)) {
                throw new IllegalArgumentException("Rollback target must be an installed feature or jar filename: " + target);
            }
        } catch (InvalidPathException e) {
            throw new IllegalArgumentException("Rollback target is not a valid path or feature id: " + target);
        }
        if (filename.isBlank()) {
            throw new IllegalArgumentException("Rollback target does not include a jar filename: " + target);
        }
        if (!filename.endsWith(".jar")) {
            filename = filename + ".jar";
        }
        Path path = FeatureSupport.normalize(root.resolve(filename));
        FeatureSupport.ensureInside(root, path);
        return path;
    }

    public static Path selectFeatureBackup(Path root, String filename, String requested) throws java.io.IOException {
        List<Path> backups = featureBackupFiles(root, filename);
        if (backups.isEmpty()) {
            throw new IllegalArgumentException("No rollback backups found for: " + filename);
        }
        String value = requested == null ? "" : requested.trim();
        if (value.isBlank() || "latest".equalsIgnoreCase(value)) {
            return backups.get(0);
        }
        for (Path backup : backups) {
            String backupName = backup.getFileName() == null ? "" : backup.getFileName().toString();
            String stem = backupName.endsWith(".jar") ? backupName.substring(0, backupName.length() - 4) : backupName;
            if (value.equals(backupName) || value.equals(stem)) {
                return backup;
            }
        }
        try {
            Path backupPath = FeatureSupport.normalize(Path.of(value));
            if (Files.isRegularFile(backupPath) && FeatureSupport.isJar(backupPath) && isInsideAnyBackupRoot(root, backupPath)) {
                return backupPath;
            }
        } catch (InvalidPathException ignored) {
            // Fall through to a clear error.
        }
        throw new IllegalArgumentException("No rollback backup matched: " + value);
    }

    public static List<FeatureBackupReport> inspectFeatureBackups(Path root, String rawTarget) throws java.io.IOException {
        Path rootDir = FeatureSupport.normalize(root);
        if (backupRoots(rootDir).stream().noneMatch(Files::isDirectory)) {
            return List.of();
        }
        List<FeatureBackupReport> backups = new ArrayList<>();
        for (Path backup : allFeatureBackupFiles(rootDir)) {
            FeatureBackupReport report = inspectFeatureBackup(rootDir, backup);
            if (matchesBackupTarget(rootDir, report, rawTarget)) {
                backups.add(report);
            }
        }
        backups.sort(FeatureBackupService::compareBackupReportsNewestFirst);
        return List.copyOf(backups);
    }

    public static FeatureBackupReport inspectFeatureBackup(Path root, Path backupPath) {
        Path backup = FeatureSupport.normalize(backupPath);
        Map<String, Object> metadata = readFeatureBackupMetadata(backup);
        FeatureJarReport jar = FeatureInspectionService.inspectJar(backup);
        String filename = FeatureSupport.firstNonBlank(
                FeatureSupport.stringValue(metadata.get("filename")),
                backupTargetFilename(backup),
                backup.getFileName() == null ? "" : backup.getFileName().toString());
        String metadataPath = backup.resolveSibling(backup.getFileName().toString() + ".json").toString();
        String createdAt = FeatureSupport.firstNonBlank(FeatureSupport.stringValue(metadata.get("created_at")), backupCreatedAtFromName(backup));
        String reason = FeatureSupport.firstNonBlank(FeatureSupport.stringValue(metadata.get("reason")), "unknown");
        String sourcePath = FeatureSupport.firstNonBlank(FeatureSupport.stringValue(metadata.get("source_path")), FeatureSupport.normalize(root.resolve(filename)).toString());
        long size = -1L;
        String hash = "";
        String error = jar.error();
        try {
            size = Files.size(backup);
        } catch (Exception e) {
            error = FeatureSupport.firstNonBlank(error, "Backup size could not be read: " + e.getMessage());
        }
        try {
            hash = FeatureSupport.sha256(backup);
        } catch (Exception e) {
            error = FeatureSupport.firstNonBlank(error, "Backup checksum could not be read: " + e.getMessage());
        }
        return new FeatureBackupReport(
                root.toString(),
                backup.toString(),
                metadataPath,
                filename,
                createdAt,
                reason,
                sourcePath,
                Files.isRegularFile(Path.of(metadataPath)),
                size,
                hash,
                jar,
                error);
    }

    public static Map<String, Object> readFeatureBackupMetadata(Path backupPath) {
        Path metadata = backupPath.resolveSibling(backupPath.getFileName().toString() + ".json");
        if (!Files.isRegularFile(metadata)) {
            return Map.of();
        }
        try (var input = Files.newInputStream(metadata)) {
            @SuppressWarnings("unchecked")
            Map<String, Object> value = new ObjectMapper().readValue(input, Map.class);
            return value == null ? Map.of() : new LinkedHashMap<>(value);
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    public static FeatureBackupPruneReport pruneFeatureBackups(
            List<FeatureBackupReport> backups,
            int keep,
            boolean dryRun) {
        Map<String, List<FeatureBackupReport>> byFilename = new LinkedHashMap<>();
        for (FeatureBackupReport backup : backups) {
            byFilename.computeIfAbsent(backup.filename(), ignored -> new ArrayList<>()).add(backup);
        }
        List<FeatureBackupPruneOperation> operations = new ArrayList<>();
        for (List<FeatureBackupReport> group : byFilename.values()) {
            group.sort(FeatureBackupService::compareBackupReportsNewestFirst);
            for (int index = 0; index < group.size(); index++) {
                FeatureBackupReport backup = group.get(index);
                if (index < keep) {
                    operations.add(new FeatureBackupPruneOperation(
                            backup.path(),
                            backup.metadataPath(),
                            backup.filename(),
                            "keep",
                            "unchanged",
                            "Kept by --keep=" + keep));
                    continue;
                }
                if (dryRun) {
                    operations.add(new FeatureBackupPruneOperation(
                            backup.path(),
                            backup.metadataPath(),
                            backup.filename(),
                            "prune",
                            "would_delete",
                            "Older than kept backup window"));
                    continue;
                }
                try {
                    Files.deleteIfExists(Path.of(backup.path()));
                    Files.deleteIfExists(Path.of(backup.metadataPath()));
                    operations.add(new FeatureBackupPruneOperation(
                            backup.path(),
                            backup.metadataPath(),
                            backup.filename(),
                            "prune",
                            "deleted",
                            "Older than kept backup window"));
                } catch (Exception e) {
                    operations.add(new FeatureBackupPruneOperation(
                            backup.path(),
                            backup.metadataPath(),
                            backup.filename(),
                            "prune",
                            "error",
                            e.getMessage()));
                }
            }
        }
        return new FeatureBackupPruneReport(dryRun, keep, operations);
    }

    public static boolean matchesBackupTarget(Path root, FeatureBackupReport backup, String rawTarget) {
        String target = rawTarget == null ? "" : rawTarget.trim();
        if (target.isBlank()) {
            return true;
        }
        if (target.equals(backup.filename())
                || target.equals(backup.path())
                || target.equals(backup.metadataPath())) {
            return true;
        }
        String stem = backup.filename().endsWith(".jar")
                ? backup.filename().substring(0, backup.filename().length() - 4)
                : backup.filename();
        if (target.equals(stem)) {
            return true;
        }
        Path backupPath = FeatureSupport.normalize(Path.of(backup.path()));
        String backupName = backupPath.getFileName() == null ? "" : backupPath.getFileName().toString();
        String backupStem = backupName.endsWith(".jar") ? backupName.substring(0, backupName.length() - 4) : backupName;
        if (target.equals(backupName) || target.equals(backupStem)) {
            return true;
        }
        try {
            if (FeatureSupport.normalize(Path.of(target)).equals(backupPath)) {
                return true;
            }
        } catch (InvalidPathException ignored) {
            // Fall through to manifest/provider matching.
        }
        return FeatureInspectionService.matchesTarget(root, backup.jar(), target);
    }

    public static FeatureBackupSelection selectFeatureBackupByMetadata(
            Path root,
            String rawTarget,
            String requested) throws java.io.IOException {
        List<Path> backups = allFeatureBackupFiles(root);
        if (backups.isEmpty()) {
            return null;
        }
        String requestedValue = requested == null ? "" : requested.trim();
        List<Path> matches = new ArrayList<>();
        for (Path backup : backups) {
            if (!requestedValue.isBlank() && !"latest".equalsIgnoreCase(requestedValue) && !matchesBackupName(backup, requestedValue)) {
                continue;
            }
            FeatureJarReport report = FeatureInspectionService.inspectJar(backup);
            if (FeatureInspectionService.matchesTarget(root, report, rawTarget)) {
                matches.add(backup);
            }
        }
        if (matches.isEmpty()) {
            return null;
        }
        Path backup = matches.stream()
                .sorted((left, right) -> right.getFileName().toString().compareTo(left.getFileName().toString()))
                .findFirst()
                .orElseThrow();
        Path parent = backup.getParent();
        String filename = parent == null || parent.getFileName() == null ? "" : parent.getFileName().toString();
        if (filename.isBlank()) {
            return null;
        }
        Path targetPath = FeatureSupport.normalize(root.resolve(filename));
        FeatureSupport.ensureInside(root, targetPath);
        return new FeatureBackupSelection(targetPath, backup);
    }

    public static int compareBackupReportsNewestFirst(FeatureBackupReport left, FeatureBackupReport right) {
        int created = right.createdAt().compareTo(left.createdAt());
        if (created != 0) {
            return created;
        }
        return right.path().compareTo(left.path());
    }

    public static boolean isRollbackFilenameTarget(String rawTarget, Path targetPath) {
        String target = rawTarget == null ? "" : rawTarget.trim();
        if (target.isBlank()) {
            return false;
        }
        String filename = targetPath == null || targetPath.getFileName() == null ? "" : targetPath.getFileName().toString();
        String stem = filename.endsWith(".jar") ? filename.substring(0, filename.length() - 4) : filename;
        if (target.equals(filename) || target.equals(stem) || target.endsWith(".jar")) {
            return true;
        }
        try {
            Path path = Path.of(target);
            return path.isAbsolute() || !path.getFileName().toString().equals(target);
        } catch (InvalidPathException ignored) {
            return false;
        }
    }

    public static boolean matchesBackupName(Path backup, String requested) {
        String value = requested == null ? "" : requested.trim();
        if (value.isBlank()) {
            return true;
        }
        String backupName = backup.getFileName() == null ? "" : backup.getFileName().toString();
        String stem = backupName.endsWith(".jar") ? backupName.substring(0, backupName.length() - 4) : backupName;
        if (value.equals(backupName) || value.equals(stem)) {
            return true;
        }
        try {
            return FeatureSupport.normalize(Path.of(value)).equals(backup);
        } catch (InvalidPathException ignored) {
            return false;
        }
    }

    public static List<Path> featureBackupFiles(Path root, String filename) throws java.io.IOException {
        List<Path> backups = new ArrayList<>();
        for (Path backupRoot : backupRoots(root)) {
            Path dir = FeatureSupport.normalize(backupRoot.resolve(filename));
            FeatureSupport.ensureInside(FeatureSupport.normalize(root), dir);
            if (!Files.isDirectory(dir)) {
                continue;
            }
            try (var stream = Files.list(dir)) {
                stream.filter(path -> Files.isRegularFile(path) && FeatureSupport.isJar(path))
                        .map(FeatureSupport::normalize)
                        .forEach(backups::add);
            }
        }
        return backups.stream()
                .sorted((left, right) -> right.getFileName().toString().compareTo(left.getFileName().toString()))
                .toList();
    }

    public static String backupTargetFilename(Path backupPath) {
        Path parent = backupPath.getParent();
        return parent == null || parent.getFileName() == null ? "" : parent.getFileName().toString();
    }

    public static String backupCreatedAtFromName(Path backupPath) {
        String name = backupPath.getFileName() == null ? "" : backupPath.getFileName().toString();
        int marker = name.indexOf("--");
        if (marker <= 0) {
            return "";
        }
        return name.substring(0, marker);
    }

    public static List<Path> allFeatureBackupFiles(Path root) throws java.io.IOException {
        List<Path> backups = new ArrayList<>();
        for (Path backupRoot : backupRoots(root)) {
            if (!Files.isDirectory(backupRoot)) {
                continue;
            }
            try (var stream = Files.walk(backupRoot, 3)) {
                stream.filter(path -> Files.isRegularFile(path) && FeatureSupport.isJar(path))
                        .map(FeatureSupport::normalize)
                        .forEach(backups::add);
            }
        }
        return backups.stream()
                .sorted((left, right) -> right.getFileName().toString().compareTo(left.getFileName().toString()))
                .toList();
    }

    public static Path backupRoot(Path featureDir) {
        Path rootDir = FeatureSupport.normalize(featureDir);
        Path backupRoot = FeatureSupport.normalize(rootDir.resolve(FeatureConstants.FEATURE_BACKUP_DIR));
        FeatureSupport.ensureInside(rootDir, backupRoot);
        return backupRoot;
    }

    public static Path legacyBackupRoot(Path featureDir) {
        Path rootDir = FeatureSupport.normalize(featureDir);
        Path backupRoot = FeatureSupport.normalize(rootDir.resolve(FeatureConstants.LEGACY_FEATURE_BACKUP_DIR));
        FeatureSupport.ensureInside(rootDir, backupRoot);
        return backupRoot;
    }

    public static List<Path> backupRoots(Path featureDir) {
        return List.of(backupRoot(featureDir), legacyBackupRoot(featureDir));
    }

    public static boolean isInsideAnyBackupRoot(Path featureDir, Path backupPath) {
        Path normalized = FeatureSupport.normalize(backupPath);
        return backupRoots(featureDir).stream().anyMatch(normalized::startsWith);
    }

}
