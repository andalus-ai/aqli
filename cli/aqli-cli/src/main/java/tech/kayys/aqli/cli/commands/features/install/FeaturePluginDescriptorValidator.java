package tech.kayys.aqli.cli.commands.features.install;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Validates the optional plugin.json descriptor against the inspected JAR.
 *
 * <p>The validator consumes parsed metadata only; archive parsing and CLI
 * reporting remain with their respective adapters.</p>
 */
public final class FeaturePluginDescriptorValidator {
    private FeaturePluginDescriptorValidator() {
    }

    public static Result validate(
            Map<String, Object> descriptor,
            String descriptorError,
            Map<String, Boolean> classPresence,
            boolean hasAqliPluginServiceEntry,
            List<String> aqliPluginProviders) {
        List<String> warnings = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        if (descriptorError != null && !descriptorError.isBlank()) {
            errors.add("Plugin descriptor is not valid JSON: " + descriptorError);
            return new Result(warnings, errors);
        }
        if (descriptor == null || descriptor.isEmpty()) {
            return new Result(warnings, errors);
        }

        String id = value(descriptor, "id");
        if (id.isBlank()) {
            warnings.add("Plugin descriptor is missing 'id'");
        }
        String mainClass = value(descriptor, "mainClass");
        if (mainClass.isBlank()) {
            warnings.add("Plugin descriptor is missing 'mainClass'");
        } else if (!isJavaClassName(mainClass)) {
            errors.add("Plugin descriptor mainClass is not a valid Java class name: " + mainClass);
        } else if (Boolean.FALSE.equals(classPresence == null ? null : classPresence.get(mainClass))) {
            errors.add("Plugin descriptor mainClass not found in jar: " + mainClass);
        }
        if (!mainClass.isBlank()
                && hasAqliPluginServiceEntry
                && !(aqliPluginProviders == null ? List.<String>of() : aqliPluginProviders).contains(mainClass)) {
            warnings.add("Plugin descriptor mainClass is not listed in AqliPlugin service providers: " + mainClass);
        }
        return new Result(warnings, errors);
    }

    private static String value(Map<String, Object> values, String key) {
        Object raw = values.get(key);
        return raw == null ? "" : String.valueOf(raw).trim();
    }

    private static boolean isJavaClassName(String value) {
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

    public record Result(List<String> warnings, List<String> errors) {
        public Result {
            warnings = warnings == null ? List.of() : List.copyOf(warnings);
            errors = errors == null ? List.of() : List.copyOf(errors);
        }
    }
}
