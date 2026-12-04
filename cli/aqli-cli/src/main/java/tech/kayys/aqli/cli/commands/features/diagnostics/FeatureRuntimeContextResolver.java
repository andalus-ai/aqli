package tech.kayys.aqli.cli.commands.features.diagnostics;

import java.io.InputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Resolves the runtime facts used by extension compatibility diagnostics.
 *
 * <p>All process state is supplied by the caller so the resolution policy can be
 * tested without mutating global JVM properties or environment variables.
 */
public final class FeatureRuntimeContextResolver {

    private static final String DEFAULT_RUNTIME_VERSION = "dev";
    private static final String AQLI_VERSION_RESOURCE = "META-INF/aqli-version.properties";
    private static final String MAVEN_VERSION_RESOURCE =
            "META-INF/maven/tech.kayys.aqli/aqli-cli/pom.properties";

    private FeatureRuntimeContextResolver() {
    }

    public static FeatureRuntimeContext resolve(
            Properties properties,
            Map<String, String> environment,
            ClassLoader classLoader) {
        Properties runtimeProperties = properties == null ? new Properties() : properties;
        Map<String, String> runtimeEnvironment = environment == null ? Map.of() : environment;

        boolean nativeImage = isNativeImage(runtimeProperties);
        return new FeatureRuntimeContext(
                runtimeVersion(runtimeProperties, classLoader),
                firstNonBlank(
                        runtimeProperties.getProperty("java.specification.version"),
                        runtimeProperties.getProperty("java.version"),
                        ""),
                nativeImage,
                !nativeImage,
                ignoredLegacyPaths(runtimeProperties, runtimeEnvironment));
    }

    private static String runtimeVersion(Properties properties, ClassLoader classLoader) {
        String configuredVersion = properties.getProperty("quarkus.application.version");
        if (hasUsableText(configuredVersion)) {
            return configuredVersion.trim();
        }
        String packagedVersion = resourceVersion(classLoader, AQLI_VERSION_RESOURCE);
        if (hasUsableText(packagedVersion)) {
            return packagedVersion.trim();
        }
        String mavenVersion = resourceVersion(classLoader, MAVEN_VERSION_RESOURCE);
        if (hasUsableText(mavenVersion)) {
            return mavenVersion.trim();
        }
        return DEFAULT_RUNTIME_VERSION;
    }

    private static String resourceVersion(ClassLoader classLoader, String resourceName) {
        try (InputStream input = classLoader == null
                ? ClassLoader.getSystemResourceAsStream(resourceName)
                : classLoader.getResourceAsStream(resourceName)) {
            if (input == null) {
                return null;
            }
            Properties metadata = new Properties();
            metadata.load(input);
            return metadata.getProperty("version");
        } catch (Exception ignored) {
            // A missing or unreadable metadata resource must not block diagnostics.
            return null;
        }
    }

    private static List<String> ignoredLegacyPaths(
            Properties properties,
            Map<String, String> environment) {
        List<String> ignored = new ArrayList<>();
        addIgnoredLegacySetting(
                ignored, "-Daqli.features.path", properties.getProperty("aqli.features.path"));
        addIgnoredLegacySetting(
                ignored, "AQLI_FEATURE_PATH", environment.get("AQLI_FEATURE_PATH"));
        return List.copyOf(ignored);
    }

    private static void addIgnoredLegacySetting(List<String> ignored, String name, String value) {
        if (hasUsableText(value)) {
            ignored.add(name + "=" + value.trim());
        }
    }

    private static boolean isNativeImage(Properties properties) {
        String imageCode = properties.getProperty("org.graalvm.nativeimage.imagecode", "");
        String imageKind = properties.getProperty("org.graalvm.nativeimage.kind", "");
        return "runtime".equalsIgnoreCase(imageCode) || !imageKind.isBlank();
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return "";
    }

    private static boolean hasUsableText(String value) {
        return value != null && !value.isBlank() && !value.contains("${");
    }
}
