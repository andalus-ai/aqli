package tech.kayys.aqli.provider.litert;

import java.util.regex.Pattern;

/**
 * Shared prompt normalization policy for the LiteRT-LM runner and CLI.
 *
 * <p>Configuration remains at each application boundary so existing system
 * property names and defaults stay compatible.</p>
 */
public final class LiteRTPromptNormalizer {

    public static final Pattern BARE_QUESTION_PATTERN = Pattern.compile(
            "(?i)^(who|what|where|when|why|how|which|whom|whose|is|are|was|were|do|does|did|can|could|should|would|will|may|might)\\b.*[^.?!]$");
    public static final String SHORT_QUESTION_INSTRUCTION =
            "Answer directly and concisely in one or two sentences. Do not ask a clarification question. "
                    + "If a term is ambiguous, answer the most common meaning first and mention common alternatives briefly.\\n"
                    + "Question: ";

    private LiteRTPromptNormalizer() {
    }

    /**
     * Normalizes a bare English question when enabled; otherwise preserves the
     * original prompt exactly. Null remains null for callers that distinguish
     * absent prompts from empty prompts.
     */
    public static String normalize(String prompt, boolean enabled) {
        if (prompt == null || !enabled) {
            return prompt;
        }
        String stripped = prompt.strip();
        if (stripped.isEmpty() || !BARE_QUESTION_PATTERN.matcher(stripped).matches()) {
            return prompt;
        }
        return SHORT_QUESTION_INSTRUCTION + Character.toUpperCase(stripped.charAt(0))
                + stripped.substring(1) + "?";
    }
}
