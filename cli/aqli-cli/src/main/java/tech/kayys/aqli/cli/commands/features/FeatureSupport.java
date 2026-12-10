package tech.kayys.aqli.cli.commands.features;

import java.util.regex.Pattern;
import java.util.Comparator;
import tech.kayys.aqli.cli.commands.FeaturesCommand;
import com.fasterxml.jackson.databind.ObjectMapper;
import tech.kayys.aqli.cli.util.ExternalPluginClasspath;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.security.CodeSource;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static tech.kayys.aqli.cli.commands.features.FeatureModels.*;

/**
 * Shared filesystem, path, hashing, JSON, and version compatibility utilities.
 */
public final class FeatureSupport {

    private FeatureSupport() {
    }

    public static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return "";
    }

    public static Object firstNonNull(Object... values) {
        if (values == null) {
            return null;
        }
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }


    public interface CheckedSupplier<T> {
        T get() throws Exception;
    }


    public static void deleteRecursively(Path root) throws java.io.IOException {
        if (root == null || !Files.exists(root)) {
            return;
        }
        try (var stream = Files.walk(root)) {
            for (Path path : stream.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }


    public static Map<String, String> stringMap(Object value) {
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

    public static Map<String, Object> objectMap(Object value) {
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


    public static List<String> mergeLists(List<String> first, List<String> second) {
        List<String> merged = new ArrayList<>();
        if (first != null) {
            merged.addAll(first);
        }
        if (second != null) {
            merged.addAll(second);
        }
        return merged;
    }

    public static List<String> orderedDistinctStrings(List<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> distinct = new LinkedHashSet<>();
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                distinct.add(value.trim());
            }
        }
        return List.copyOf(distinct);
    }

    public static String sha256(Path path) throws java.io.IOException {
        try (var input = Files.newInputStream(path)) {
            return sha256(input);
        }
    }

    public static String sha256(ZipFile zip, ZipEntry entry) throws java.io.IOException {
        try (var input = zip.getInputStream(entry)) {
            return sha256(input);
        }
    }

    public static String sha256(java.io.InputStream input) throws java.io.IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[1024 * 1024];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                if (read > 0) {
                    digest.update(buffer, 0, read);
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    public static String shortHash(String hash) {
        if (hash == null) {
            return "";
        }
        String text = hash.trim();
        return text.length() <= 12 ? text : text.substring(0, 12);
    }

    public static long longValue(Object value, long fallback) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value != null) {
            try {
                return Long.parseLong(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    public static String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }


    public static List<Path> runtimeFeatureRoots() {
        return runtimeFeatureRoots(List.of());
    }

    public static List<Path> configuredFeatureRoots(List<String> configuredRoots) {
        List<Path> roots = new ArrayList<>();
        if (configuredRoots != null) {
            for (String root : configuredRoots) {
                addConfiguredRoots(roots, root);
            }
        }
        return roots.stream()
                .map(FeatureSupport::normalize)
                .distinct()
                .toList();
    }

    public static List<Path> runtimeFeatureRoots(List<String> extraRoots) {
        List<Path> roots = new ArrayList<>();
        if (extraRoots != null) {
            for (String root : extraRoots) {
                addConfiguredRoots(roots, root);
            }
        }
        addConfiguredRoots(roots, System.getProperty(FeatureConstants.EXTENSION_PATH_PROPERTY));
        addConfiguredRoots(roots, System.getenv(FeatureConstants.EXTENSION_PATH_ENV));
        String home = System.getProperty("user.home");
        if (home != null && !home.isBlank()) {
            roots.add(Path.of(home, ".aqli", "extensions"));
        }
        return roots.stream()
                .map(FeatureSupport::normalize)
                .distinct()
                .toList();
    }

    public static Path installDirectory(String configured) {
        if (configured != null && !configured.isBlank()) {
            return normalize(Path.of(configured.trim()));
        }
        String home = System.getProperty("user.home");
        if (home == null || home.isBlank()) {
            throw new IllegalStateException("Cannot resolve user home for default extension directory");
        }
        return normalize(Path.of(home, ".aqli", "extensions"));
    }

    public static Path installTargetDirectory(String outputDir, String pluginDir, FeatureJarReport report) {
        if (pluginDir != null && !pluginDir.isBlank()) {
            return pluginDirectory(pluginDir);
        }
        if ((outputDir == null || outputDir.isBlank()) && modelFamilyOnly(report)) {
            return pluginDirectory(null);
        }
        return installDirectory(outputDir);
    }

    public static Path pluginDirectory(String configured) {
        if (configured != null && !configured.isBlank()) {
            return normalize(Path.of(configured.trim()));
        }
        return normalize(ExternalPluginClasspath.defaultPluginDirectory());
    }

    public static boolean pluginInstallRequested(String pluginDir, String outputDir, FeatureJarReport report) {
        return pluginDir != null && !pluginDir.isBlank()
                || ((outputDir == null || outputDir.isBlank()) && modelFamilyOnly(report));
    }

    public static List<String> modelFamilyPluginInstallReadinessErrors(FeatureJarReport report) {
        if (report == null) {
            return List.of();
        }
        List<String> errors = new ArrayList<>();
        if (!report.hasAqliPluginServiceEntry()) {
            errors.add("Model-family plugin install requires " + FeatureConstants.AQLI_PLUGIN_SERVICE_ENTRY
                    + " so aqli-plugin-core can discover it");
        } else if (report.aqliPluginProviders().isEmpty()) {
            errors.add("Model-family plugin install requires at least one AqliPlugin service provider");
        }
        if (!report.hasPluginDescriptor()) {
            errors.add("Model-family plugin install requires root " + FeatureConstants.PLUGIN_DESCRIPTOR_ENTRY
                    + " with mainClass for aqli-plugin-core JarPluginLoader");
        } else {
            String mainClass = FeatureManifestSupport.manifestValue(report.pluginDescriptor(), "mainClass");
            if (mainClass.isBlank()) {
                errors.add("Model-family plugin install requires root " + FeatureConstants.PLUGIN_DESCRIPTOR_ENTRY
                        + " mainClass for aqli-plugin-core JarPluginLoader");
            } else if (report.hasAqliPluginServiceEntry()
                    && !report.aqliPluginProviders().contains(mainClass)) {
                errors.add("Model-family plugin install requires plugin.json mainClass to be listed in "
                        + FeatureConstants.AQLI_PLUGIN_SERVICE_ENTRY + ": " + mainClass);
            }
        }
        return List.copyOf(errors);
    }

    public static boolean modelFamilyOnly(FeatureJarReport report) {
        return report != null
                && report.hasModelFamilyServiceEntry()
                && !report.hasServiceEntry()
                && !report.hasAdapterServiceEntry();
    }

    public static Path legacyInstallDirectory(String configured) {
        if (configured != null && !configured.isBlank()) {
            return normalize(Path.of(configured.trim()));
        }
        String home = System.getProperty("user.home");
        if (home == null || home.isBlank()) {
            throw new IllegalStateException("Cannot resolve user home for legacy extension directory");
        }
        return normalize(Path.of(home, ".aqli", "features"));
    }

    public static void addConfiguredRoots(List<Path> roots, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        String normalizedSeparators = value.contains(File.pathSeparator)
                ? value
                : value.replace(',', File.pathSeparatorChar);
        String[] parts = normalizedSeparators.split(Pattern.quote(File.pathSeparator));
        for (String part : parts) {
            String text = part == null ? "" : part.trim();
            if (text.isEmpty()) {
                continue;
            }
            try {
                roots.add(Path.of(text));
            } catch (InvalidPathException ignored) {
                // The doctor output will simply omit invalid paths.
            }
        }
    }


    public static FeatureRuntimeContext runtimeCompatibilityContext() {
        return new FeatureRuntimeContext(
                runtimeAqliVersion(),
                firstNonBlank(System.getProperty("java.specification.version"), System.getProperty("java.version"), ""),
                isNativeImageRuntime(),
                !isNativeImageRuntime(),
                ignoredLegacyExtensionPathSettings());
    }

    public static List<String> ignoredLegacyExtensionPathSettings() {
        List<String> ignored = new ArrayList<>();
        addIgnoredLegacySetting(ignored, "-D" + FeatureConstants.LEGACY_FEATURE_PATH_PROPERTY, System.getProperty(FeatureConstants.LEGACY_FEATURE_PATH_PROPERTY));
        addIgnoredLegacySetting(ignored, FeatureConstants.LEGACY_FEATURE_PATH_ENV, System.getenv(FeatureConstants.LEGACY_FEATURE_PATH_ENV));
        return List.copyOf(ignored);
    }

    public static void addIgnoredLegacySetting(List<String> ignored, String name, String value) {
        if (hasUsableText(value)) {
            ignored.add(name + "=" + value.trim());
        }
    }

    public static String runtimeAqliVersion() {
        String quarkusVersion = System.getProperty("quarkus.application.version");
        if (hasUsableText(quarkusVersion)) {
            return quarkusVersion.trim();
        }
        try (var input = FeatureSupport.class.getResourceAsStream("/META-INF/aqli-version.properties")) {
            if (input != null) {
                var props = new java.util.Properties();
                props.load(input);
                String version = props.getProperty("version");
                if (hasUsableText(version)) {
                    return version.trim();
                }
            }
        } catch (Exception ignored) {
            // Fall through to Maven metadata.
        }
        try (var input = FeatureSupport.class.getResourceAsStream(
                "/META-INF/maven/tech.kayys.aqli/aqli-cli/pom.properties")) {
            if (input != null) {
                var props = new java.util.Properties();
                props.load(input);
                String version = props.getProperty("version");
                if (hasUsableText(version)) {
                    return version.trim();
                }
            }
        } catch (Exception ignored) {
            // Fall through to default.
        }
        return FeatureConstants.DEFAULT_RUNTIME_VERSION;
    }

    public static boolean hasUsableText(String value) {
        return value != null && !value.isBlank() && !value.contains("${");
    }

    public static boolean isNativeImageRuntime() {
        String imageCode = System.getProperty("org.graalvm.nativeimage.imagecode", "");
        String imageKind = System.getProperty("org.graalvm.nativeimage.kind", "");
        return "runtime".equalsIgnoreCase(imageCode) || !imageKind.isBlank();
    }

    public static VersionRequirementCheck checkVersionRequirement(String actual, String requirement) {
        String trimmed = requirement == null ? "" : requirement.trim();
        if (trimmed.isBlank() || "*".equals(trimmed)) {
            return new VersionRequirementCheck(true, true);
        }
        if (trimmed.contains("||")) {
            return new VersionRequirementCheck(false, false);
        }
        for (String rawPart : trimmed.split(",")) {
            String part = rawPart.trim();
            if (part.isEmpty()) {
                continue;
            }
            VersionRequirementCheck check = checkSingleVersionRequirement(actual, part);
            if (!check.understood() || !check.compatible()) {
                return check;
            }
        }
        return new VersionRequirementCheck(true, true);
    }

    public static VersionRequirementCheck checkSingleVersionRequirement(String actual, String requirement) {
        String operator = "";
        String expected = requirement;
        for (String candidate : List.of(">=", "<=", "==", "=", ">", "<")) {
            if (requirement.startsWith(candidate)) {
                operator = candidate;
                expected = requirement.substring(candidate.length()).trim();
                break;
            }
        }
        if (expected.isBlank()) {
            return new VersionRequirementCheck(false, false);
        }
        if (operator.isBlank() && hasVersionWildcard(expected)) {
            return new VersionRequirementCheck(versionWildcardMatches(actual, expected), true);
        }
        SimpleVersion actualVersion = SimpleVersion.parse(actual);
        SimpleVersion expectedVersion = SimpleVersion.parse(expected);
        if (!actualVersion.parsed() || !expectedVersion.parsed()) {
            if (operator.isBlank() || "=".equals(operator) || "==".equals(operator)) {
                return new VersionRequirementCheck(normalizeVersionText(actual).equals(normalizeVersionText(expected)), true);
            }
            return new VersionRequirementCheck(false, false);
        }
        int comparison = actualVersion.compareTo(expectedVersion);
        boolean compatible = switch (operator) {
            case ">" -> comparison > 0;
            case ">=" -> comparison >= 0;
            case "<" -> comparison < 0;
            case "<=" -> comparison <= 0;
            case "=", "==" -> comparison == 0;
            default -> false;
        };
        if (operator.isBlank()) {
            compatible = comparison == 0;
        }
        return new VersionRequirementCheck(compatible, true);
    }

    public static boolean hasVersionWildcard(String value) {
        return value != null && (value.contains("*") || value.toLowerCase(Locale.ROOT).contains("x"));
    }

    public static boolean versionWildcardMatches(String actual, String expected) {
        List<String> actualParts = versionCore(actual);
        List<String> expectedParts = versionCore(expected);
        if (actualParts.isEmpty() || expectedParts.isEmpty()) {
            return false;
        }
        for (int i = 0; i < expectedParts.size(); i++) {
            String expectedPart = expectedParts.get(i).toLowerCase(Locale.ROOT);
            if ("*".equals(expectedPart) || "x".equals(expectedPart)) {
                return true;
            }
            if (i >= actualParts.size() || !expectedPart.equals(actualParts.get(i))) {
                return false;
            }
        }
        return actualParts.size() == expectedParts.size();
    }

    public static List<String> versionCore(String value) {
        String normalized = normalizeVersionText(value);
        if (normalized.isBlank()) {
            return List.of();
        }
        String core = normalized.split("[-+]", 2)[0];
        List<String> parts = new ArrayList<>();
        for (String part : core.split("\\.")) {
            String text = part.trim().toLowerCase(Locale.ROOT);
            if (!text.isBlank()) {
                parts.add(text);
            }
        }
        return parts;
    }

    public static String normalizeVersionText(String value) {
        String text = value == null ? "" : value.trim();
        if (text.startsWith("v") || text.startsWith("V")) {
            text = text.substring(1);
        }
        return text;
    }


    public static boolean isFeatureId(String value) {
        return value != null && value.matches("[a-z0-9][a-z0-9._-]*");
    }

    public static boolean isJavaClassName(String value) {
        if (value == null || value.isBlank() || value.contains("..")) {
            return false;
        }
        String[] parts = value.split("\\.");
        if (parts.length == 0) {
            return false;
        }
        for (String part : parts) {
            if (part.isBlank() || !Character.isJavaIdentifierStart(part.charAt(0))) {
                return false;
            }
            for (int i = 1; i < part.length(); i++) {
                if (!Character.isJavaIdentifierPart(part.charAt(i))) {
                    return false;
                }
            }
        }
        return true;
    }

    public static String simpleClassName(String className) {
        int dot = className == null ? -1 : className.lastIndexOf('.');
        return dot < 0 ? String.valueOf(className) : className.substring(dot + 1);
    }

    public static boolean isJar(Path path) {
        String name = path.getFileName() == null ? "" : path.getFileName().toString();
        return name.endsWith(".jar");
    }

    public static boolean isZip(Path path) {
        String name = path.getFileName() == null ? "" : path.getFileName().toString();
        return name.endsWith(".zip");
    }

    public static Path normalize(Path path) {
        return path.toAbsolutePath().normalize();
    }

    public static void ensureInside(Path root, Path target) {
        Path normalizedRoot = normalize(root);
        Path normalizedTarget = normalize(target);
        if (!normalizedTarget.startsWith(normalizedRoot)) {
            throw new IllegalArgumentException("Path escapes extension directory: " + normalizedTarget);
        }
    }

    public static String codeSource(Class<?> type) {
        try {
            CodeSource codeSource = type.getProtectionDomain().getCodeSource();
            if (codeSource == null || codeSource.getLocation() == null) {
                return "";
            }
            return Path.of(codeSource.getLocation().toURI()).toAbsolutePath().normalize().toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static String metadataText(Map<String, Object> metadata, String... keys) {
        if (metadata == null || metadata.isEmpty()) {
            return "";
        }
        for (String key : keys) {
            Object value = metadata.get(key);
            if (value != null) {
                String text = String.valueOf(value).trim();
                if (!text.isEmpty()) {
                    return text;
                }
            }
        }
        return "";
    }

    public static String truncate(String value, int width) {
        if (value == null) {
            return "";
        }
        if (value.length() <= width) {
            return value;
        }
        return value.substring(0, Math.max(0, width - 3)) + "...";
    }

    public static void printObjectJson(Map<String, Object> value) {
        try {
            System.out.println(objectJson(value));
        } catch (Exception e) {
            System.err.println("Failed to write extension JSON: " + e.getMessage());
        }
    }

    public static String objectJson(Map<String, Object> value) throws java.io.IOException {
        return new ObjectMapper()
                .writerWithDefaultPrettyPrinter()
                .writeValueAsString(value);
    }

    public static void printErrorJson(String action, String error) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("action", action);
        value.put("error", error == null ? "" : error);
        printObjectJson(value);
    }

}
