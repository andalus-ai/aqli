package tech.kayys.aqli.cli.commands.features.install;

import tech.kayys.aqli.cli.commands.features.packaging.ExtensionPackageReader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Verifies an installed extension against its persisted install-lock metadata.
 *
 * <p>This class performs read-only integrity checks. Lockfile persistence and
 * repair/write orchestration remain responsibilities of their respective services.</p>
 */
public final class FeatureInstallLockVerifier {
    private FeatureInstallLockVerifier() {
    }

    public static List<String> verify(
            Path jarPath,
            Map<String, Object> lockEntry,
            Map<String, Object> currentEntry) {
        if (jarPath == null || lockEntry == null || lockEntry.isEmpty()) {
            return List.of();
        }
        Path normalizedJar = normalize(jarPath);
        List<String> warnings = new ArrayList<>();
        String expectedHash = stringValue(lockEntry.get("sha256"));
        if (!expectedHash.isBlank()) {
            try {
                String actualHash = sha256(normalizedJar);
                if (!expectedHash.equalsIgnoreCase(actualHash)) {
                    warnings.add("Extension jar checksum differs from install lock: expected "
                            + shortHash(expectedHash) + ", actual " + shortHash(actualHash));
                }
            } catch (Exception e) {
                warnings.add("Extension jar checksum could not be verified: " + e.getMessage());
            }
        }
        long expectedSize = longValue(lockEntry.get("size_bytes"), -1L);
        if (expectedSize >= 0) {
            try {
                long actualSize = Files.size(normalizedJar);
                if (expectedSize != actualSize) {
                    warnings.add("Extension jar size differs from install lock: expected "
                            + expectedSize + " bytes, actual " + actualSize + " bytes");
                }
            } catch (Exception e) {
                warnings.add("Extension jar size could not be verified: " + e.getMessage());
            }
        }
        String lockedPath = stringValue(lockEntry.get("path"));
        if (!lockedPath.isBlank()) {
            try {
                Path expectedPath = normalize(Path.of(lockedPath));
                if (!expectedPath.equals(normalizedJar)) {
                    warnings.add("Extension jar path differs from install lock: expected "
                            + expectedPath + ", actual " + normalizedJar);
                }
            } catch (InvalidPathException e) {
                warnings.add("Extension install lock path is invalid: " + lockedPath);
            }
        }
        appendSourcePackageWarnings(lockEntry, warnings);
        appendTokenizerInstallLockWarnings(lockEntry, currentEntry, warnings);
        return List.copyOf(warnings);
    }

    public static String tokenizerStatus(Map<String, Object> lockEntry, Map<String, Object> currentEntry) {
        if (!hasTokenizerMetadata(currentEntry)) {
            return "not_applicable";
        }
        if (!hasTokenizerMetadata(lockEntry)) {
            return "missing";
        }
        return tokenizerMetadataMatches(lockEntry, currentEntry) ? "ok" : "stale";
    }

    private static void appendTokenizerInstallLockWarnings(
            Map<String, Object> lockEntry,
            Map<String, Object> currentEntry,
            List<String> warnings) {
        if (!hasTokenizerMetadata(currentEntry)) {
            return;
        }
        if (!hasTokenizerMetadata(lockEntry)) {
            warnings.add("Extension install lock is missing tokenizer metadata; run aqli extensions doctor --repair");
            return;
        }
        if (!tokenizerMetadataMatches(lockEntry, currentEntry)) {
            warnings.add("Extension install lock tokenizer metadata differs from jar metadata; run aqli extensions doctor --repair");
        }
    }

    private static boolean hasTokenizerMetadata(Map<String, Object> entry) {
        return entry != null
                && (!stringValue(entry.get("plugin_tokenizer_kind")).isBlank()
                || !manifestStringList(entry.get("plugin_tokenizer_kinds")).isEmpty()
                || !stringValue(entry.get("plugin_tokenizer_metadata_status")).isBlank()
                || !stringValue(entry.get("plugin_tokenizer_metadata_pending_reason")).isBlank()
                || !manifestStringList(entry.get("model_family_tokenizer_kinds")).isEmpty()
                || !manifestStringList(entry.get("model_family_tokenizer_metadata_statuses")).isEmpty()
                || !objectMap(entry.get("model_family_tokenizer_metadata_pending_reasons")).isEmpty()
                || !stringValue(entry.get("tokenizer_kind")).isBlank()
                || !manifestStringList(entry.get("tokenizer_kinds")).isEmpty()
                || !stringValue(entry.get("tokenizer_metadata_status")).isBlank()
                || !stringValue(entry.get("tokenizer_metadata_pending_reason")).isBlank());
    }

    private static boolean tokenizerMetadataMatches(Map<String, Object> left, Map<String, Object> right) {
        return stringValue(left.get("plugin_tokenizer_kind")).equals(stringValue(right.get("plugin_tokenizer_kind")))
                && manifestStringList(left.get("plugin_tokenizer_kinds")).equals(manifestStringList(right.get("plugin_tokenizer_kinds")))
                && stringValue(left.get("plugin_tokenizer_metadata_status")).equals(stringValue(right.get("plugin_tokenizer_metadata_status")))
                && stringValue(left.get("plugin_tokenizer_metadata_pending_reason")).equals(stringValue(right.get("plugin_tokenizer_metadata_pending_reason")))
                && manifestStringList(left.get("model_family_tokenizer_kinds")).equals(manifestStringList(right.get("model_family_tokenizer_kinds")))
                && manifestStringList(left.get("model_family_tokenizer_metadata_statuses")).equals(manifestStringList(right.get("model_family_tokenizer_metadata_statuses")))
                && objectMap(left.get("model_family_tokenizer_metadata_pending_reasons")).equals(objectMap(right.get("model_family_tokenizer_metadata_pending_reasons")))
                && stringValue(left.get("tokenizer_kind")).equals(stringValue(right.get("tokenizer_kind")))
                && manifestStringList(left.get("tokenizer_kinds")).equals(manifestStringList(right.get("tokenizer_kinds")))
                && stringValue(left.get("tokenizer_metadata_status")).equals(stringValue(right.get("tokenizer_metadata_status")))
                && stringValue(left.get("tokenizer_metadata_pending_reason")).equals(stringValue(right.get("tokenizer_metadata_pending_reason")));
    }

    private static void appendSourcePackageWarnings(Map<String, Object> lockEntry, List<String> warnings) {
        if (!(lockEntry.get("source_package") instanceof Map<?, ?> rawPackage)) {
            return;
        }
        String packagePathText = stringValue(rawPackage.get("path"));
        if (packagePathText.isBlank()) {
            return;
        }
        Path packagePath;
        try {
            packagePath = normalize(Path.of(packagePathText));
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
        String expectedHash = stringValue(rawPackage.get("sha256"));
        if (!expectedHash.isBlank()) {
            try {
                String actualHash = sha256(packagePath);
                if (!expectedHash.equalsIgnoreCase(actualHash)) {
                    warnings.add("Extension source package checksum differs from install lock: expected "
                            + shortHash(expectedHash) + ", actual " + shortHash(actualHash));
                }
            } catch (Exception e) {
                warnings.add("Extension source package checksum could not be verified: " + e.getMessage());
            }
        }
        long expectedSize = longValue(rawPackage.get("size_bytes"), -1L);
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

    private static void appendSourcePackageArtifactLockWarnings(
            Map<String, Object> lockEntry,
            Map<?, ?> rawPackage,
            List<String> warnings) {
        String expectedHash = stringValue(rawPackage.get("artifact_sha256"));
        String installedHash = stringValue(lockEntry.get("sha256"));
        if (!expectedHash.isBlank() && !installedHash.isBlank() && !expectedHash.equalsIgnoreCase(installedHash)) {
            warnings.add("Extension source package artifact checksum differs from installed jar lock: expected "
                    + shortHash(expectedHash) + ", installed " + shortHash(installedHash));
        }
        long expectedSize = longValue(rawPackage.get("artifact_size_bytes"), -1L);
        long installedSize = longValue(lockEntry.get("size_bytes"), -1L);
        if (expectedSize >= 0 && installedSize >= 0 && expectedSize != installedSize) {
            warnings.add("Extension source package artifact size differs from installed jar lock: expected "
                    + expectedSize + " bytes, installed " + installedSize + " bytes");
        }
    }

    private static void appendSourcePackageStructureWarnings(
            Path packagePath,
            Map<?, ?> rawPackage,
            List<String> warnings) {
        try (ZipFile zip = new ZipFile(packagePath.toFile())) {
            String expectedManifestEntry = stringValue(rawPackage.get("manifest_entry"));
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
                    manifestEntry = ExtensionPackageReader.findPackageManifestEntry(zip);
                } catch (Exception e) {
                    warnings.add("Extension source package descriptor could not be found: " + e.getMessage());
                    return;
                }
            }
            Map<String, Object> packageManifest;
            try {
                packageManifest = ExtensionPackageReader.readZipJsonObject(zip, manifestEntry);
            } catch (Exception e) {
                warnings.add("Extension source package descriptor could not be read: " + e.getMessage());
                return;
            }
            appendSourcePackageManifestWarning(rawPackage, packageManifest, "id", warnings);
            appendSourcePackageManifestWarning(rawPackage, packageManifest, "name", warnings);
            appendSourcePackageManifestWarning(rawPackage, packageManifest, "version", warnings);
            appendSourcePackageManifestWarning(rawPackage, packageManifest, "kind", warnings);
            appendSourcePackageRequiresWarning(rawPackage, packageManifest, warnings);

            String expectedArtifactEntry = stringValue(rawPackage.get("artifact_entry"));
            if (!expectedArtifactEntry.isBlank()) {
                ZipEntry artifactEntry = zip.getEntry(expectedArtifactEntry);
                if (artifactEntry == null || artifactEntry.isDirectory()) {
                    warnings.add("Extension source package jar artifact entry is missing: " + expectedArtifactEntry);
                } else {
                    appendSourcePackageArtifactEntryWarnings(zip, artifactEntry, rawPackage, warnings);
                }
            } else {
                try {
                    String inferredEntry = ExtensionPackageReader.safeZipEntryName(
                            ExtensionPackageReader.zipEntryRoot(manifestEntry.getName()),
                            ExtensionPackageReader.packageJarArtifactPath(packageManifest));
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

    private static void appendSourcePackageArtifactEntryWarnings(
            ZipFile zip,
            ZipEntry artifactEntry,
            Map<?, ?> rawPackage,
            List<String> warnings) {
        long expectedSize = longValue(rawPackage.get("artifact_size_bytes"), -1L);
        long actualSize = artifactEntry.getSize();
        if (expectedSize >= 0 && actualSize >= 0 && expectedSize != actualSize) {
            warnings.add("Extension source package jar artifact size differs from install lock: expected "
                    + expectedSize + " bytes, actual " + actualSize + " bytes");
        }
        String expectedHash = stringValue(rawPackage.get("artifact_sha256"));
        if (!expectedHash.isBlank()) {
            try {
                String actualHash = sha256(zip, artifactEntry);
                if (!expectedHash.equalsIgnoreCase(actualHash)) {
                    warnings.add("Extension source package jar artifact checksum differs from install lock: expected "
                            + shortHash(expectedHash) + ", actual " + shortHash(actualHash));
                }
            } catch (Exception e) {
                warnings.add("Extension source package jar artifact checksum could not be verified: " + e.getMessage());
            }
        }
    }

    private static void appendSourcePackageManifestWarning(
            Map<?, ?> rawPackage,
            Map<String, Object> packageManifest,
            String key,
            List<String> warnings) {
        String expected = stringValue(rawPackage.get(key));
        if (expected.isBlank()) {
            return;
        }
        String actual = stringValue(packageManifest.get(key));
        if (!expected.equals(actual)) {
            warnings.add("Extension source package " + key + " differs from install lock: expected "
                    + expected + ", actual " + (actual.isBlank() ? "<blank>" : actual));
        }
    }

    private static void appendSourcePackageRequiresWarning(
            Map<?, ?> rawPackage,
            Map<String, Object> packageManifest,
            List<String> warnings) {
        Map<String, String> expected = stringMap(rawPackage.get("requires"));
        if (expected.isEmpty()) {
            return;
        }
        Map<String, String> actual = stringMap(packageManifest.get("requires"));
        if (!expected.equals(actual)) {
            warnings.add("Extension source package requires differs from install lock: expected "
                    + expected + ", actual " + actual);
        }
    }

    private static Map<String, String> stringMap(Object value) {
        if (!(value instanceof Map<?, ?> rawMap)) {
            return Map.of();
        }
        Map<String, String> result = new LinkedHashMap<>();
        rawMap.forEach((key, item) -> {
            if (key != null) {
                result.put(String.valueOf(key).trim(), stringValue(item));
            }
        });
        return Map.copyOf(result);
    }

    private static Map<String, Object> objectMap(Object value) {
        if (!(value instanceof Map<?, ?> rawMap)) {
            return Map.of();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        rawMap.forEach((key, item) -> {
            if (key != null) {
                result.put(String.valueOf(key), item);
            }
        });
        return result;
    }

    private static List<String> manifestStringList(Object value) {
        if (value == null) return List.of();
        List<String> result = new ArrayList<>();
        if (value instanceof Iterable<?> items) {
            for (Object item : items) {
                if (item != null && !String.valueOf(item).isBlank()) result.add(String.valueOf(item).trim());
            }
        } else if (value instanceof String text) {
            for (String item : text.split(",")) if (!item.isBlank()) result.add(item.trim());
        } else if (!String.valueOf(value).isBlank()) {
            result.add(String.valueOf(value).trim());
        }
        return List.copyOf(result);
    }

    private static String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private static long longValue(Object value, long fallback) {
        if (value instanceof Number number) return number.longValue();
        if (value != null) {
            try {
                return Long.parseLong(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private static Path normalize(Path path) {
        return path.toAbsolutePath().normalize();
    }

    private static String shortHash(String hash) {
        String value = hash == null ? "" : hash.trim();
        return value.length() <= 12 ? value : value.substring(0, 12);
    }

    private static String sha256(Path path) throws IOException {
        try (var input = Files.newInputStream(path)) {
            return sha256(input);
        }
    }

    private static String sha256(ZipFile zip, ZipEntry entry) throws IOException {
        try (var input = zip.getInputStream(entry)) {
            return sha256(input);
        }
    }

    private static String sha256(java.io.InputStream input) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[1024 * 1024];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                if (read > 0) digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }
}
