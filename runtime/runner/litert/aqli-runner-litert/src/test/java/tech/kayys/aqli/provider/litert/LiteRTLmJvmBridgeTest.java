package tech.kayys.aqli.provider.litert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class LiteRTLmJvmBridgeTest {

    private static final String NORMALIZE_PROPERTY =
            LiteRTLmJvmBridge.NORMALIZE_SHORT_QUESTIONS_PROPERTY;
    private static final String BACKEND_PROPERTY = LiteRTLmJvmBridge.BACKEND_PROPERTY;
    private final String previousNormalization = System.getProperty(NORMALIZE_PROPERTY);
    private final String previousBackend = System.getProperty(BACKEND_PROPERTY);

    @AfterEach
    void restoreProperties() {
        if (previousNormalization == null) {
            System.clearProperty(NORMALIZE_PROPERTY);
        } else {
            System.setProperty(NORMALIZE_PROPERTY, previousNormalization);
        }
        if (previousBackend == null) {
            System.clearProperty(BACKEND_PROPERTY);
        } else {
            System.setProperty(BACKEND_PROPERTY, previousBackend);
        }
    }

    @Test
    void resolvesMetalAliasToGpuBackend() {
        System.setProperty(BACKEND_PROPERTY, "metal");

        assertEquals("GPU", LiteRTLmJvmBridge.backendName(false));
    }

    @Test
    void reportsConfiguredBackendInsteadOfInferringFromGpuFlag() {
        System.setProperty(BACKEND_PROPERTY, "npu");

        assertEquals("NPU", LiteRTLmJvmBridge.backendName(false));
        assertEquals("NPU", LiteRTLmJvmBridge.backendName(true));
    }

    @Test
    void normalizesBareQuestionWhenEnabled() {
        System.setProperty(NORMALIZE_PROPERTY, "true");

        assertEquals(
                "Answer directly and concisely in one or two sentences. Do not ask a clarification question. "
                        + "If a term is ambiguous, answer the most common meaning first and mention common alternatives briefly.\n"
                        + "Question: What is LiteRT?",
                LiteRTLmJvmBridge.promptForModel("what is LiteRT"));
    }

    @Test
    void preservesPromptWhenNormalizationDisabled() {
        System.setProperty(NORMALIZE_PROPERTY, "false");

        assertEquals("what is LiteRT", LiteRTLmJvmBridge.promptForModel("what is LiteRT"));
    }

    @Test
    void approximateLimiterPreservesChunkBoundariesAndStopsAtLimit() {
        LiteRTLmJvmBridge.ApproximateTokenStreamLimiter limiter =
                new LiteRTLmJvmBridge.ApproximateTokenStreamLimiter(2);

        assertEquals("hello", limiter.offer("hello "));
        assertEquals(" world", limiter.offer("world "));
        assertEquals("", limiter.offer("third"));

        assertEquals(2, limiter.emittedTokenCount());
        assertTrue(limiter.atLimit());
    }

    @Test
    void approximateLimiterDoesNotEmitWhitespaceAfterLimit() {
        LiteRTLmJvmBridge.ApproximateTokenStreamLimiter limiter =
                new LiteRTLmJvmBridge.ApproximateTokenStreamLimiter(1);

        assertEquals("hello", limiter.offer("hello "));
        assertEquals("", limiter.offer("world"));
        assertFalse(limiter.offer(" ignored").length() > 0);
        assertTrue(limiter.atLimit());
    }
}
