package tech.kayys.aqli.cli.commands;

import java.util.Locale;

/**
 * Pure eligibility rules for the optional standalone inference routes.
 *
 * <p>This class deliberately owns routing policy only. Argument construction,
 * model resolution, execution, and fallback handling remain with the
 * format-specific standalone runners and the full CLI.</p>
 */
final class StandaloneRunPolicy {
    private StandaloneRunPolicy() {
    }

    private static boolean hasPrompt(String value) {
        return value != null && !value.isBlank();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static boolean isUnspecifiedOrLiteRtProvider(String value) {
        return isBlank(value) || isLiteRtProvider(value);
    }

    private static boolean isLiteRtProvider(String value) {
        if (value == null) {
            return false;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        return normalized.equals("litert") || normalized.equals("litertlm");
    }
}
