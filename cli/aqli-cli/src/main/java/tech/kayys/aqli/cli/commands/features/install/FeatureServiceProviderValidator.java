package tech.kayys.aqli.cli.commands.features.install;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Validates service-provider declarations discovered while inspecting an extension JAR.
 *
 * <p>This policy is independent of archive reading and CLI presentation. Callers
 * supply the service-entry state and the class-presence index produced by inspection.</p>
 */
public final class FeatureServiceProviderValidator {
    private FeatureServiceProviderValidator() {
    }

    public static Result validate(List<ServiceEntry> entries, Map<String, Boolean> classPresence) {
        List<String> warnings = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        Map<String, Boolean> knownClasses = classPresence == null ? Map.of() : classPresence;

        for (ServiceEntry entry : entries == null ? List.<ServiceEntry>of() : entries) {
            if (entry == null || !entry.present()) {
                continue;
            }
            if (entry.providers().isEmpty()) {
                errors.add(entry.emptyMessage());
                continue;
            }

            Set<String> seen = new LinkedHashSet<>();
            Set<String> duplicates = new LinkedHashSet<>();
            for (String provider : entry.providers()) {
                if (!seen.add(provider)) {
                    duplicates.add(provider);
                }
                if (!FeatureJavaClassNameValidator.isValid(provider)) {
                    errors.add(entry.label() + " is not a valid Java class name: " + provider);
                } else if (Boolean.FALSE.equals(knownClasses.get(provider))) {
                    errors.add(entry.label() + " class not found in jar: " + provider);
                }
            }
            duplicates.forEach(provider -> warnings.add(entry.label() + " is duplicated: " + provider));
        }
        return new Result(warnings, errors);
    }


    public record ServiceEntry(
            boolean present,
            List<String> providers,
            String label,
            String emptyMessage) {
        public ServiceEntry {
            providers = providers == null ? List.of() : List.copyOf(providers);
            label = label == null ? "Extension service provider" : label;
            emptyMessage = emptyMessage == null ? "Extension jar service entry has no providers" : emptyMessage;
        }
    }

    public record Result(List<String> warnings, List<String> errors) {
        public Result {
            warnings = warnings == null ? List.of() : List.copyOf(warnings);
            errors = errors == null ? List.of() : List.copyOf(errors);
        }
    }
}
