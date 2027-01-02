package tech.kayys.aqli.cli.commands;

import java.util.Locale;

/**
 * Eligibility rules for selecting the cached Gemma 4 Mobile QAT LiteRT
 * artifact as an alternate runtime.
 *
 * <p>This is intentionally separate from generic LiteRT file routing: it
 * decides whether the cache lookup may be attempted, not whether a discovered
 * artifact wins the runtime-selection policy.</p>
 */
final class CachedGemma4LiteRtRunPolicy {

    private CachedGemma4LiteRtRunPolicy() {
    }

    static boolean shouldUse(Request request) {
        return request.enabled()
                && hasText(request.modelId())
                && isBlank(request.modelFile())
                && isBlank(request.modelDir())
                && (request.modelPath() == null || request.modelPath().isEmpty())
                && isUnspecifiedOrLiteRtProvider(request.requestedProviderId())
                && (!request.providerExplicit() || isLiteRtProvider(request.requestedProviderId()))
                && request.simpleTextRun();
    }

    private static boolean hasText(String value) {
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

    record Request(
            boolean enabled,
            String modelId,
            String modelFile,
            String modelDir,
            String modelPath,
            String requestedProviderId,
            boolean providerExplicit,
            boolean simpleTextRun) {
    }
}
