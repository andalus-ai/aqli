package tech.kayys.aqli.cli.commands.features.install;

/** Shared Java binary-name syntax check for extension metadata validation. */
public final class FeatureJavaClassNameValidator {
    private FeatureJavaClassNameValidator() {
    }

    public static boolean isValid(String value) {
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
}
