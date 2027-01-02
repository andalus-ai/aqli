package tech.kayys.aqli.cli.commands.features.install;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Evaluates extension runtime requirements against the versions supplied by the runtime.
 *
 * <p>This validator is pure: runtime discovery, manifest parsing, and CLI reporting
 * remain with their respective adapters.</p>
 */
public final class ManifestRuntimeCompatibilityValidator {
    private ManifestRuntimeCompatibilityValidator() {
    }

    public static Result validate(Map<String, Object> manifest, RuntimeContext runtime) {
        List<String> warnings = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        Object rawRequires = manifest == null ? null : manifest.get("requires");
        if (rawRequires == null) {
            warnings.add("Extension manifest has no 'requires' compatibility metadata");
            return new Result(warnings, errors);
        }
        if (!(rawRequires instanceof Map<?, ?> rawMap)) {
            warnings.add("Extension manifest 'requires' should be an object");
            return new Result(warnings, errors);
        }

        Map<String, Object> requires = new java.util.LinkedHashMap<>();
        rawMap.forEach((key, value) -> {
            if (key != null) {
                requires.put(String.valueOf(key).trim(), value);
            }
        });
        RuntimeContext context = runtime == null ? new RuntimeContext("", "") : runtime;
        boolean hasAqliRequirement = false;
        hasAqliRequirement |= validateVersionRequirement(
                requires, "aqli", context.aqliVersion(), "Aqli", warnings, errors);
        hasAqliRequirement |= validateVersionRequirement(
                requires, "aqli_runtime", context.aqliVersion(), "Aqli runtime", warnings, errors);
        hasAqliRequirement |= validateVersionRequirement(
                requires, "aqli_cli", context.aqliVersion(), "Aqli CLI", warnings, errors);
        hasAqliRequirement |= validateVersionRequirement(
                requires, "aqli_spi", context.aqliVersion(), "Aqli SPI", warnings, errors);
        if (!hasAqliRequirement) {
            warnings.add("Extension manifest 'requires' does not declare Aqli runtime or SPI compatibility");
        }
        validateVersionRequirement(requires, "java", context.javaVersion(), "Java", warnings, errors);
        return new Result(warnings, errors);
    }

    private static boolean validateVersionRequirement(
            Map<String, Object> requires,
            String key,
            String actual,
            String label,
            List<String> warnings,
            List<String> errors) {
        if (requires == null || !requires.containsKey(key)) {
            return false;
        }
        String requirement = String.valueOf(requires.get(key) == null ? "" : requires.get(key)).trim();
        if (requirement.isBlank()) {
            warnings.add("Extension manifest requires." + key + " is blank");
            return true;
        }
        VersionRequirementCheck check = checkVersionRequirement(actual, requirement);
        if (!check.understood()) {
            warnings.add("Extension requires " + key + " version '" + requirement
                    + "' but Aqli could not parse this constraint; current " + label + " version is " + actual);
        } else if (!check.compatible()) {
            errors.add("Extension requires " + key + " " + requirement
                    + " but current " + label + " version is " + actual);
        }
        return true;
    }

    static VersionRequirementCheck checkVersionRequirement(String actual, String requirement) {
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

    private static VersionRequirementCheck checkSingleVersionRequirement(String actual, String requirement) {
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
                return new VersionRequirementCheck(
                        normalizeVersionText(actual).equals(normalizeVersionText(expected)), true);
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

    private static boolean hasVersionWildcard(String value) {
        return value != null && (value.contains("*") || value.toLowerCase(Locale.ROOT).contains("x"));
    }

    private static boolean versionWildcardMatches(String actual, String expected) {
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

    private static List<String> versionCore(String value) {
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

    private static String normalizeVersionText(String value) {
        String text = value == null ? "" : value.trim();
        if (text.startsWith("v") || text.startsWith("V")) {
            text = text.substring(1);
        }
        return text;
    }

    public record RuntimeContext(String aqliVersion, String javaVersion) {
        public RuntimeContext {
            aqliVersion = aqliVersion == null ? "" : aqliVersion;
            javaVersion = javaVersion == null ? "" : javaVersion;
        }
    }

    record VersionRequirementCheck(boolean compatible, boolean understood) {
    }

    private record SimpleVersion(int major, int minor, int patch, boolean parsed)
            implements Comparable<SimpleVersion> {
        static SimpleVersion parse(String value) {
            List<String> parts = versionCore(value);
            if (parts.isEmpty()) {
                return new SimpleVersion(0, 0, 0, false);
            }
            int major = parseVersionPart(parts, 0);
            int minor = parseVersionPart(parts, 1);
            int patch = parseVersionPart(parts, 2);
            boolean parsed = major >= 0
                    && (parts.size() < 2 || minor >= 0)
                    && (parts.size() < 3 || patch >= 0);
            return new SimpleVersion(Math.max(major, 0), Math.max(minor, 0), Math.max(patch, 0), parsed);
        }

        private static int parseVersionPart(List<String> parts, int index) {
            if (index >= parts.size()) {
                return 0;
            }
            String value = parts.get(index);
            if (!value.matches("\\d+")) {
                return -1;
            }
            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException e) {
                return -1;
            }
        }

        @Override
        public int compareTo(SimpleVersion other) {
            int majorCompare = Integer.compare(major, other.major);
            if (majorCompare != 0) {
                return majorCompare;
            }
            int minorCompare = Integer.compare(minor, other.minor);
            if (minorCompare != 0) {
                return minorCompare;
            }
            return Integer.compare(patch, other.patch);
        }
    }

    public record Result(List<String> warnings, List<String> errors) {
        public Result {
            warnings = warnings == null ? List.of() : List.copyOf(warnings);
            errors = errors == null ? List.of() : List.copyOf(errors);
        }
    }
}