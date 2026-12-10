package tech.kayys.aqli.cli.commands;

import java.util.Locale;
import java.util.Set;

/**
 * Canonical provider identity rules shared by CLI routing decisions.
 *
 * <p>This policy normalizes provider identifiers only. It does not choose a
 * provider, infer one from a model format, or alter runtime routing precedence.</p>
 */
final class ProviderIdentityPolicy {

    private static final Set<String> REMOTE_PROVIDERS = Set.of(
            "openai", "mistral", "anthropic", "gemini", "cerebras", "deepseek", "ollama");

    private ProviderIdentityPolicy() {
    }

    static String normalize(String providerId) {
        if (providerId == null) {
            return null;
        }
        String normalized = providerId.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            return normalized;
        }
        return switch (normalized) {
            case "torch", "torchscript", "pytorch" -> "libtorch";
            default -> normalized;
        };
    }

    static boolean is(String providerId, String expectedProviderId) {
        String normalized = normalize(providerId);
        return normalized != null && normalized.equals(normalize(expectedProviderId));
    }

    static boolean isRemote(String providerId) {
        String normalized = normalize(providerId);
        return normalized != null && REMOTE_PROVIDERS.contains(normalized);
    }
}
