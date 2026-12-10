package tech.kayys.aqli.cli.commands;

import java.util.Locale;

/** Pure eligibility rules for the generic standalone LiteRT model-file route. */
final class LiteRtStandaloneRunPolicy {

    private LiteRtStandaloneRunPolicy() {
    }

    static boolean shouldUse(Request request) {
        return !request.routeReportJson()
                && request.enabled()
                && hasPrompt(request.prompt())
                && isUnspecifiedOrLiteRtProvider(request.providerId())
                && request.liteRtModelFile()
                && request.simpleTextRun();
    }

    private static boolean hasPrompt(String value) {
        return value != null && !value.isBlank();
    }

    private static boolean isUnspecifiedOrLiteRtProvider(String value) {
        return value == null || value.isBlank() || isLiteRtProvider(value);
    }

    private static boolean isLiteRtProvider(String value) {
        if (value == null) {
            return false;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        return normalized.equals("litert") || normalized.equals("litertlm");
    }

    record Request(
            boolean routeReportJson,
            boolean enabled,
            String prompt,
            String providerId,
            boolean liteRtModelFile,
            boolean simpleTextRun) {
    }
}
