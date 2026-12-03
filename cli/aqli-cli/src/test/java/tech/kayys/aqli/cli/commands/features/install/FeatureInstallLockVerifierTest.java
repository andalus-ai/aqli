package tech.kayys.aqli.cli.commands.features.install;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class FeatureInstallLockVerifierTest {
    @TempDir Path tempDir;

    @Test
    void verifiesInstalledJarChecksumSizeAndPath() throws Exception {
        Path jar = tempDir.resolve("demo.jar");
        Files.writeString(jar, "jar-content");
        var warnings = FeatureInstallLockVerifier.verify(jar,
                Map.of("sha256", "wrong", "size_bytes", 1L, "path", tempDir.resolve("other.jar").toString()),
                Map.of());

        assertTrue(warnings.stream().anyMatch(value -> value.contains("jar checksum differs")));
        assertTrue(warnings.stream().anyMatch(value -> value.contains("jar size differs")));
        assertTrue(warnings.stream().anyMatch(value -> value.contains("jar path differs")));
    }

    @Test
    void reportsTokenizerMetadataAsMissingStaleOrCurrent() {
        Map<String, Object> current = Map.of(
                "tokenizer_kind", "sentencepiece",
                "tokenizer_kinds", java.util.List.of("sentencepiece", "bpe"),
                "tokenizer_metadata_status", "complete");

        assertEquals("missing", FeatureInstallLockVerifier.tokenizerStatus(Map.of(), current));
        assertEquals("ok", FeatureInstallLockVerifier.tokenizerStatus(current, current));
        assertEquals("stale", FeatureInstallLockVerifier.tokenizerStatus(
                Map.of("tokenizer_kind", "bpe"), current));
        assertEquals("not_applicable", FeatureInstallLockVerifier.tokenizerStatus(Map.of(), Map.of()));
    }

    @Test
    void verifiesSourcePackageIntegrityDescriptorAndEmbeddedJar() throws Exception {
        Path embeddedJar = tempDir.resolve("embedded.jar");
        Files.writeString(embeddedJar, "embedded-jar");
        byte[] jarBytes = Files.readAllBytes(embeddedJar);
        Path packagePath = tempDir.resolve("extension.zip");
        String manifest = """
                {"id":"actual-id","name":"Demo","version":"1.0","kind":"extension",
                 "artifacts":[{"type":"java-jar","path":"lib/demo.jar"}]}
                """;
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(packagePath))) {
            zip.putNextEntry(new ZipEntry("aqli-package.json"));
            zip.write(manifest.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("lib/demo.jar"));
            zip.write(jarBytes);
            zip.closeEntry();
        }

        Map<String, Object> sourcePackage = Map.ofEntries(
                Map.entry("path", packagePath.toString()),
                Map.entry("sha256", "wrong-package-hash"),
                Map.entry("size_bytes", 1L),
                Map.entry("manifest_entry", "aqli-package.json"),
                Map.entry("artifact_entry", "lib/demo.jar"),
                Map.entry("artifact_sha256", "wrong-artifact-hash"),
                Map.entry("artifact_size_bytes", 1L),
                Map.entry("id", "expected-id"),
                Map.entry("name", "Demo"),
                Map.entry("version", "1.0"),
                Map.entry("kind", "extension"));
        Map<String, Object> lockEntry = Map.of(
                "sha256", sha256(jarBytes),
                "size_bytes", (long) jarBytes.length,
                "source_package", sourcePackage);

        var warnings = FeatureInstallLockVerifier.verify(embeddedJar, lockEntry, Map.of());
        assertTrue(warnings.stream().anyMatch(value -> value.contains("source package checksum differs")));
        assertTrue(warnings.stream().anyMatch(value -> value.contains("source package size differs")));
        assertTrue(warnings.stream().anyMatch(value -> value.contains("source package jar artifact checksum differs")));
        assertTrue(warnings.stream().anyMatch(value -> value.contains("source package jar artifact size differs")));
        assertTrue(warnings.stream().anyMatch(value -> value.contains("source package id differs")));
    }

    private static String sha256(byte[] value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));
    }
}
