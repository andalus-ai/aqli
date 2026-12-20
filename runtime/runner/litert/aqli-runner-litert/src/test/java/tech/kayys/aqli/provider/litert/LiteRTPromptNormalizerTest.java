package tech.kayys.aqli.provider.litert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class LiteRTPromptNormalizerTest {

    @Test
    void normalizesBareQuestionAndPreservesOriginalWhitespacePolicy() {
        assertEquals(
                "Answer directly and concisely in one or two sentences. Do not ask a clarification question. "
                        + "If a term is ambiguous, answer the most common meaning first and mention common alternatives briefly.\\n"
                        + "Question: What is LiteRT?",
                LiteRTPromptNormalizer.normalize("what is LiteRT", true));
    }

    @Test
    void leavesStatementsAndAlreadyPunctuatedQuestionsUnchanged() {
        assertEquals("Explain LiteRT.", LiteRTPromptNormalizer.normalize("Explain LiteRT.", true));
        assertEquals("what is LiteRT?", LiteRTPromptNormalizer.normalize("what is LiteRT?", true));
    }

    @Test
    void disabledNormalizationPreservesPromptExactly() {
        assertEquals("  what is LiteRT  ", LiteRTPromptNormalizer.normalize("  what is LiteRT  ", false));
    }

    @Test
    void nullRemainsNull() {
        assertNull(LiteRTPromptNormalizer.normalize(null, true));
    }
}
