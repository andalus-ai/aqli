package tech.kayys.aqli.cli.commands.features.install;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class FeatureSourcePackageProvenanceEnricherTest {
    @TempDir Path tempDir;

    @Test
    void enrichesExistingPackageProvenanceAndPreservesRecordedValues() throws Exception {
        byte[] artifact = "installed-jar-content".getBytes(StandardCharsets.UTF_8);
        Path archive = packageArchive("demo.zip", artifact);
        Map<String, Object> provenance = new LinkedHashMap<>();
        provenance.put("path", archive.toString());
        provenance.put("install_filename", "demo.jar");
        provenance.put("id", "legacy-id");
        Map<String, Object> previous = lockEntry(sha256(artifact), provenance);

        Map<String, Object> repaired = FeatureSourcePackageProvenanceEnricher.enrich(previous, previous);

        Map<?, ?> enriched = (Map<?, ?>) repaired.get("source_package");
        assertEquals("legacy-id", enriched.get("id"));
        assertEquals("demo.jar", enriched.get("install_filename"));
        assertEquals("demo-extension", enriched.get("name"));
        assertEquals("1.2.3", enriched.get("version"));
        assertEquals("model-family", enriched.get("kind"));
        assertEquals(sha256(artifact), enriched.get("artifact_sha256"));
        assertEquals((long) artifact.length, ((Number) enriched.get("artifact_size_bytes")).longValue());
        assertEquals(archive.toString(), enriched.get("path"));
    }

    @Test
    void rejectsPackageProvenanceWhenArtifactNoLongerMatchesInstalledJar() throws Exception {
        Path archive = packageArchive("stale.zip", "different-artifact".getBytes(StandardCharsets.UTF_8));
        Map<String, Object> provenance = Map.of("path", archive.toString());
        Map<String, Object> previous = lockEntry("old-installed-hash", provenance);
        Map<String, Object> base = lockEntry("new-installed-hash", Map.of());

        Map<String, Object> repaired = FeatureSourcePackageProvenanceEnricher.enrich(previous, base);

        assertFalse(repaired.containsKey("source_package"));
    }

    @Test
    void leavesEntryWithoutPreviousPackageProvenanceUnchanged() {
        Map<String, Object> previous = lockEntry("same-hash", Map.of());
        Map<String, Object> base = lockEntry("same-hash", Map.of());

        assertEquals(base, FeatureSourcePackageProvenanceEnricher.enrich(previous, base));
    }

    @Test
    void toleratesMissingPackageArchiveWithoutFailingRepair() {
        Map<String, Object> provenance = Map.of("path", tempDir.resolve("missing.zip").toString());
        Map<String, Object> previous = lockEntry("same-hash", provenance);

        Map<String, Object> repaired = FeatureSourcePackageProvenanceEnricher.enrich(previous, previous);

        assertEquals(provenance, repaired.get("source_package"));
    }

    private Path packageArchive(String filename, byte[] artifact) throws Exception {
        Path archive = tempDir.resolve(filename);
        Map<String, Object> manifest = Map.of(
                "id", "demo-extension",
                "name", "Demo Extension",
                "version", "1.2.3",
                "kind", "model-family",
                "artifacts", java.util.List.of(Map.of("type", "java-jar", "path", "lib/demo.jar")),
                "requires", Map.of("aqli", ">=1.0"));
        String json = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(manifest);
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(archive))) {
            zip.putNextEntry(new ZipEntry("aqli-package.json"));
            zip.write(json.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("lib/demo.jar"));
            zip.write(artifact);
            zip.closeEntry();
        }
        return archive;
    }

    private static Map<String, Object> lockEntry(String hash, Map<String, Object> sourcePackage) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("sha256", hash);
        entry.put("size_bytes", 12L);
        if (!sourcePackage.isEmpty()) {
            entry.put("source_package", sourcePackage);
        }
        return entry;
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
