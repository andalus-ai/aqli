package tech.kayys.aqli.cli.commands.features.install;

import tech.kayys.aqli.cli.commands.features.packaging.ExtensionPackageReader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Enriches install-lock source-package provenance from the original package archive.
 *
 * <p>Optional provenance must never prevent an install-lock repair. Existing values are
 * preserved, and package metadata is attached to the repaired entry only when the
 * package artifact fingerprint still matches the installed JAR.</p>
 */
public final class FeatureSourcePackageProvenanceEnricher {
    private FeatureSourcePackageProvenanceEnricher() {
    }

    public static Map<String, Object> enrich(Map<String, Object> previous, Map<String, Object> base) {
        Map<String, Object> next = new LinkedHashMap<>(base == null ? Map.of() : base);
        if (previous == null || !(previous.get("source_package") instanceof Map<?, ?> rawPackage)) {
            return next;
        }

        Map<String, Object> sourcePackage = enrichSourcePackage(rawPackage);
        if (sourcePackage.isEmpty()) {
            return next;
        }

        String currentJarHash = stringValue(next.get("sha256"));
        String previousJarHash = stringValue(previous.get("sha256"));
        String packageArtifactHash = stringValue(sourcePackage.get("artifact_sha256"));
        boolean sameJar = !currentJarHash.isBlank() && currentJarHash.equalsIgnoreCase(previousJarHash);
        boolean packageMatchesJar = !currentJarHash.isBlank()
                && !packageArtifactHash.isBlank()
                && currentJarHash.equalsIgnoreCase(packageArtifactHash);
        if (sameJar || packageMatchesJar) {
            next.put("source_package", sourcePackage);
        }
        return next;
    }

    private static Map<String, Object> enrichSourcePackage(Map<?, ?> rawPackage) {
        Map<String, Object> sourcePackage = objectMap(rawPackage);
        String packagePathText = stringValue(sourcePackage.get("path"));
        if (packagePathText.isBlank()) {
            return sourcePackage;
        }

        Path packagePath;
        try {
            packagePath = Path.of(packagePathText).toAbsolutePath().normalize();
        } catch (InvalidPathException e) {
            return sourcePackage;
        }
        if (!Files.isRegularFile(packagePath)) {
            return sourcePackage;
        }

        putIfMissing(sourcePackage, "size_bytes", () -> Files.size(packagePath));
        putIfMissing(sourcePackage, "sha256", () -> sha256(packagePath));

        try (ZipFile zip = new ZipFile(packagePath.toFile())) {
            ZipEntry manifestEntry = sourcePackageManifestEntry(zip, sourcePackage);
            if (manifestEntry == null) {
                return sourcePackage;
            }
            putIfMissing(sourcePackage, "manifest_entry", manifestEntry::getName);
            Map<String, Object> packageManifest = ExtensionPackageReader.readZipJsonObject(zip, manifestEntry);
            putManifestIfMissing(sourcePackage, packageManifest, "id");
            putManifestIfMissing(sourcePackage, packageManifest, "name");
            putManifestIfMissing(sourcePackage, packageManifest, "version");
            putManifestIfMissing(sourcePackage, packageManifest, "kind");
            if (!sourcePackage.containsKey("requires")
                    && packageManifest.get("requires") instanceof Map<?, ?> rawRequires) {
                sourcePackage.put("requires", objectMap(rawRequires));
            }

            ZipEntry artifactEntry = sourcePackageArtifactEntry(zip, manifestEntry, packageManifest, sourcePackage);
            if (artifactEntry != null) {
                putIfMissing(sourcePackage, "artifact_entry", artifactEntry::getName);
                putIfMissing(sourcePackage, "artifact_size_bytes", artifactEntry::getSize);
                putIfMissing(sourcePackage, "artifact_sha256", () -> sha256(zip, artifactEntry));
            }
        } catch (Exception ignored) {
            // Provenance is advisory; an unreadable source package must not block repair.
        }
        return sourcePackage;
    }

    private static ZipEntry sourcePackageManifestEntry(ZipFile zip, Map<String, Object> sourcePackage) {
        String entryName = stringValue(sourcePackage.get("manifest_entry"));
        if (!entryName.isBlank()) {
            ZipEntry entry = zip.getEntry(entryName);
            if (entry != null && !entry.isDirectory()) {
                return entry;
            }
        }
        try {
            return ExtensionPackageReader.findPackageManifestEntry(zip);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static ZipEntry sourcePackageArtifactEntry(
            ZipFile zip, ZipEntry manifestEntry, Map<String, Object> packageManifest,
            Map<String, Object> sourcePackage) {
        String entryName = stringValue(sourcePackage.get("artifact_entry"));
        if (!entryName.isBlank()) {
            ZipEntry entry = zip.getEntry(entryName);
            if (entry != null && !entry.isDirectory()) {
                return entry;
            }
        }
        try {
            ZipEntry entry = zip.getEntry(ExtensionPackageReader.safeZipEntryName(
                    ExtensionPackageReader.zipEntryRoot(manifestEntry.getName()),
                    ExtensionPackageReader.packageJarArtifactPath(packageManifest)));
            return entry == null || entry.isDirectory() ? null : entry;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static void putManifestIfMissing(Map<String, Object> target, Map<String, Object> manifest, String key) {
        String value = stringValue(manifest.get(key));
        if (!value.isBlank() && !target.containsKey(key)) {
            target.put(key, value);
        }
    }

    private static void putIfMissing(Map<String, Object> target, String key, CheckedSupplier<?> supplier) {
        if (target.containsKey(key)) {
            return;
        }
        try {
            Object value = supplier.get();
            if (value != null) {
                target.put(key, value);
            }
        } catch (Exception ignored) {
            // Keep repair resilient when optional package metadata cannot be read.
        }
    }

    private static Map<String, Object> objectMap(Map<?, ?> source) {
        Map<String, Object> result = new LinkedHashMap<>();
        source.forEach((key, value) -> {
            if (key != null) {
                result.put(String.valueOf(key), value);
            }
        });
        return result;
    }

    private static String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private static String sha256(Path path) throws IOException {
        try (var input = Files.newInputStream(path)) {
            MessageDigest digest = newDigest();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        }
    }

    private static String sha256(ZipFile zip, ZipEntry entry) throws IOException {
        try (var input = zip.getInputStream(entry)) {
            MessageDigest digest = newDigest();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        }
    }

    private static MessageDigest newDigest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    @FunctionalInterface
    private interface CheckedSupplier<T> {
        T get() throws Exception;
    }
}
