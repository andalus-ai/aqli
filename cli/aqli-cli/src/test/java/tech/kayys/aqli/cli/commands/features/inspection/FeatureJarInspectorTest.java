package tech.kayys.aqli.cli.commands.features.inspection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FeatureJarInspectorTest {
    @TempDir
    Path tempDir;

    @Test
    void readsServiceProvidersManifestsAndClassPresence() throws Exception {
        Path jar = tempDir.resolve("extension.jar");
        try (JarOutputStream output = new JarOutputStream(new ByteArrayOutputStream())) {
            // The archive is written below through the helper to keep entry construction deterministic.
        }
        writeJar(jar,
                "META-INF/services/tech.kayys.aqli.spi.pipeline.ModelPipeline",
                "# comment\nexample.pipeline.TextPipeline\n\n",
                "META-INF/aqli-extension.json",
                "{\"id\":\"text.extension\",\"capabilities\":[{\"class\":\"example.capability.TextCapability\"}]}",
                "plugin.json",
                "{\"mainClass\":\"example.plugin.MainPlugin\"}",
                "example/pipeline/TextPipeline.class", "class-bytes",
                "example/capability/TextCapability.class", "class-bytes");

        var result = FeatureJarInspector.inspect(jar);
        assertEquals(jar.toString(), result.path());
        assertTrue(result.hasServiceEntry());
        assertEquals(java.util.List.of("example.pipeline.TextPipeline"), result.providers());
        assertEquals("text.extension", result.manifest().get("id"));
        assertEquals("META-INF/aqli-extension.json", result.manifestEntryName());
        assertEquals("example.plugin.MainPlugin", result.pluginDescriptor().get("mainClass"));
        assertTrue(result.classPresence().get("example.pipeline.TextPipeline"));
        assertTrue(result.classPresence().get("example.capability.TextCapability"));
        assertTrue(result.classPresence().get("example.plugin.MainPlugin") == false);
        assertEquals(null, result.error());
    }

    @Test
    void fallsBackToLegacyManifestWhenCanonicalManifestIsAbsent() throws Exception {
        Path jar = tempDir.resolve("legacy.jar");
        writeJar(jar, "META-INF/aqli-feature.json", "{\"id\":\"legacy.extension\"}");
        var result = FeatureJarInspector.inspect(jar);
        assertEquals("legacy.extension", result.manifest().get("id"));
        assertEquals("META-INF/aqli-feature.json", result.manifestEntryName());
    }

    @Test
    void reportsMalformedManifestWithoutDiscardingOtherInspectionResults() throws Exception {
        Path jar = tempDir.resolve("malformed.jar");
        writeJar(jar,
                "META-INF/services/tech.kayys.aqli.spi.pipeline.ModelPipeline",
                "example.pipeline.ValidPipeline",
                "META-INF/aqli-extension.json", "{not-json");
        var result = FeatureJarInspector.inspect(jar);
        assertTrue(result.hasServiceEntry());
        assertEquals(java.util.List.of("example.pipeline.ValidPipeline"), result.providers());
        assertNotNull(result.manifestError());
        assertEquals(null, result.error());
    }

    @Test
    void returnsAnInspectionErrorForAnUnreadableArchive() {
        var result = FeatureJarInspector.inspect(tempDir.resolve("missing.jar"));
        assertFalse(result.hasServiceEntry());
        assertNotNull(result.error());
    }

    private static void writeJar(Path path, String... entries) throws Exception {
        if (entries.length % 2 != 0) throw new IllegalArgumentException("Expected entry/value pairs");
        try (JarOutputStream output = new JarOutputStream(java.nio.file.Files.newOutputStream(path))) {
            for (int i = 0; i < entries.length; i += 2) {
                output.putNextEntry(new JarEntry(entries[i]));
                output.write(entries[i + 1].getBytes(StandardCharsets.UTF_8));
                output.closeEntry();
            }
        }
    }
}
