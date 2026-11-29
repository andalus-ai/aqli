package tech.kayys.aqli.cli.commands.features.backup;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Owns backup artifact storage and sidecar metadata, not capability selection or rollback policy. */
public final class FeatureBackupStore {
    public static final String BACKUP_DIRECTORY = ".aqli-extension-backups";
    public static final String LEGACY_BACKUP_DIRECTORY = ".aqli-feature-backups";
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private FeatureBackupStore() {}

    public static Artifact copy(Path featureDir, Path jarPath, String reason) throws IOException {
        Path root = normalize(featureDir), source = normalize(jarPath);
        ensureInside(root, source);
        if (!Files.isRegularFile(source)) throw new IOException("Extension jar not found for backup: " + source);
        String filename = source.getFileName() == null ? source.toString() : source.getFileName().toString();
        Path directory = normalize(backupRoot(root).resolve(filename));
        ensureInside(root, directory);
        Files.createDirectories(directory);
        Instant createdAt = Instant.now();
        Path target = uniquePath(directory, timestamp(createdAt), filename);
        Files.copy(source, target);
        return new Artifact(root, source, target, metadataPath(target), filename, createdAt,
                reason == null || reason.isBlank() ? "backup" : reason);
    }

    public static void writeMetadata(Artifact artifact, Map<String, Object> metadata) throws IOException {
        Files.writeString(artifact.metadataPath(),
                MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(metadata) + System.lineSeparator(),
                java.nio.charset.StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    }

    public static Map<String, Object> readMetadata(Path backupPath) {
        Path metadata = metadataPath(backupPath);
        if (!Files.isRegularFile(metadata)) return Map.of();
        try (var input = Files.newInputStream(metadata)) {
            Map<?, ?> value = MAPPER.readValue(input, Map.class);
            if (value == null) return Map.of();
            Map<String, Object> result = new LinkedHashMap<>();
            value.forEach((key, entry) -> { if (key != null) result.put(String.valueOf(key), entry); });
            return result;
        } catch (Exception ignored) { return Map.of(); }
    }

    public static List<Path> filesFor(Path root, String filename) throws IOException {
        Path normalizedRoot = normalize(root);
        List<Path> backups = new ArrayList<>();
        for (Path backupRoot : roots(normalizedRoot)) {
            Path directory = normalize(backupRoot.resolve(filename));
            ensureInside(normalizedRoot, directory);
            if (!Files.isDirectory(directory)) continue;
            try (var stream = Files.list(directory)) {
                stream.filter(path -> Files.isRegularFile(path) && isJar(path))
                        .map(FeatureBackupStore::normalize).forEach(backups::add);
            }
        }
        return backups.stream().sorted((left, right) ->
                right.getFileName().toString().compareTo(left.getFileName().toString())).toList();
    }

    public static List<Path> allFiles(Path root) throws IOException {
        Path normalizedRoot = normalize(root);
        List<Path> backups = new ArrayList<>();
        for (Path backupRoot : roots(normalizedRoot)) {
            if (!Files.isDirectory(backupRoot)) continue;
            try (var stream = Files.walk(backupRoot, 3)) {
                stream.filter(path -> Files.isRegularFile(path) && isJar(path))
                        .map(FeatureBackupStore::normalize).forEach(backups::add);
            }
        }
        return backups.stream().sorted((left, right) ->
                right.getFileName().toString().compareTo(left.getFileName().toString())).toList();
    }

    public static void delete(Path backupPath) throws IOException {
        Path backup = normalize(backupPath);
        Path parent = backup.getParent();
        Path backupRoot = parent == null ? null : parent.getParent();
        Path installRoot = backupRoot == null ? null : backupRoot.getParent();
        if (installRoot == null || roots(installRoot).stream().noneMatch(backupRoot::equals)) {
            throw new IOException("Refusing to delete a path outside extension backup storage: " + backup);
        }
        Files.deleteIfExists(backup);
        Files.deleteIfExists(metadataPath(backup));
    }

    public static Path metadataPath(Path backupPath) {
        Path backup = normalize(backupPath);
        return backup.resolveSibling(backup.getFileName().toString() + ".json");
    }
    public static Path backupRoot(Path featureDir) { return normalize(featureDir).resolve(BACKUP_DIRECTORY); }
    public static Path legacyBackupRoot(Path featureDir) { return normalize(featureDir).resolve(LEGACY_BACKUP_DIRECTORY); }
    public static List<Path> roots(Path featureDir) {
        return List.of(backupRoot(featureDir), legacyBackupRoot(featureDir));
    }
    private static Path uniquePath(Path directory, String stamp, String filename) {
        Path candidate = normalize(directory.resolve(stamp + "--" + filename));
        int counter = 1;
        while (Files.exists(candidate)) candidate = normalize(directory.resolve(stamp + "-" + counter++ + "--" + filename));
        return candidate;
    }
    private static String timestamp(Instant instant) {
        return instant.toString().replace("-", "").replace(":", "").replace(".", "");
    }
    private static boolean isJar(Path path) {
        return path.getFileName() != null && path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar");
    }
    private static Path normalize(Path path) { return path.toAbsolutePath().normalize(); }
    private static void ensureInside(Path root, Path candidate) throws IOException {
        if (!normalize(candidate).startsWith(normalize(root))) throw new IOException("Path escapes extension backup root: " + candidate);
    }
    public record Artifact(Path root, Path sourcePath, Path path, Path metadataPath,
            String filename, Instant createdAt, String reason) {}
}
