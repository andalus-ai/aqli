package tech.kayys.aqli.cli.commands.features.diagnostics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;

import org.junit.jupiter.api.Test;

class FeatureRuntimeContextResolverTest {

    @Test
    void configuredVersionAndProcessFactsTakePrecedence() {
        Properties properties = new Properties();
        properties.setProperty("quarkus.application.version", " 1.2.3 ");
        properties.setProperty("java.version", "25");
        properties.setProperty("org.graalvm.nativeimage.imagecode", "runtime");
        properties.setProperty("aqli.features.path", "  ~/.aqli/legacy  ");

        FeatureRuntimeContext context = FeatureRuntimeContextResolver.resolve(
                properties, Map.of("AQLI_FEATURE_PATH", " /legacy/extensions "), null);

        assertEquals("1.2.3", context.aqliVersion());
        assertEquals("25", context.javaVersion());
        assertTrue(context.nativeImage());
        assertFalse(context.dynamicExtensionLoading());
        assertEquals(
                java.util.List.of(
                        "-Daqli.features.path=~/.aqli/legacy",
                        "AQLI_FEATURE_PATH=/legacy/extensions"),
                context.ignoredLegacyExtensionPaths());
    }

    @Test
    void packagedVersionResourcePrecedesMavenMetadata() {
        FeatureRuntimeContext context = FeatureRuntimeContextResolver.resolve(
                new Properties(), Map.of(), resources(
                        "META-INF/aqli-version.properties", "version=2.4.0\n",
                        "META-INF/maven/tech.kayys.aqli/aqli-cli/pom.properties", "version=3.0.0\n"));

        assertEquals("2.4.0", context.aqliVersion());
    }

    @Test
    void fallsBackToMavenMetadataWhenPrimaryResourceHasNoVersion() {
        FeatureRuntimeContext context = FeatureRuntimeContextResolver.resolve(
                new Properties(), Map.of(), resources(
                        "META-INF/aqli-version.properties", "build=local\n",
                        "META-INF/maven/tech.kayys.aqli/aqli-cli/pom.properties", "version=3.1.0\n"));

        assertEquals("3.1.0", context.aqliVersion());
    }

    @Test
    void ignoresUnresolvedVersionAndUsesDevWhenMetadataIsUnavailable() {
        Properties properties = new Properties();
        properties.setProperty("quarkus.application.version", "${project.version}");

        FeatureRuntimeContext context = FeatureRuntimeContextResolver.resolve(
                properties, Map.of(), resources());

        assertEquals("dev", context.aqliVersion());
        assertEquals("", context.javaVersion());
        assertFalse(context.nativeImage());
        assertTrue(context.dynamicExtensionLoading());
        assertEquals("jvm-dynamic", context.toMap().get("extension_loading_mode"));
    }

    @Test
    void nativeImageKindAlsoDisablesDynamicExtensionLoading() {
        Properties properties = new Properties();
        properties.setProperty("org.graalvm.nativeimage.kind", "executable");

        FeatureRuntimeContext context = FeatureRuntimeContextResolver.resolve(
                properties, Map.of(), null);

        assertTrue(context.nativeImage());
        assertFalse(context.dynamicExtensionLoading());
        assertEquals("aot-only", context.toMap().get("extension_loading_mode"));
    }

    private static ClassLoader resources(String... entries) {
        Map<String, String> values = new java.util.LinkedHashMap<>();
        for (int index = 0; index + 1 < entries.length; index += 2) {
            values.put(entries[index], entries[index + 1]);
        }
        return new ClassLoader(null) {
            @Override
            public InputStream getResourceAsStream(String name) {
                String value = values.get(name);
                return value == null ? null : new ByteArrayInputStream(
                        value.getBytes(StandardCharsets.ISO_8859_1));
            }
        };
    }
}
