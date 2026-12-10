package tech.kayys.aqli.cli.commands;

import org.junit.jupiter.api.Test;

import java.util.List;
import tech.kayys.aqli.cli.commands.conversation.SystemPromptRunOptions;
import tech.kayys.aqli.cli.commands.image.VisionInputRunOptions;
import tech.kayys.aqli.cli.commands.ocr.OcrOutputRunOptions;
import tech.kayys.aqli.cli.commands.retrieval.RetrievalContextRunOptions;
import tech.kayys.aqli.cli.commands.session.ConversationSessionRunOptions;
import tech.kayys.aqli.cli.commands.text.TextRunOptions;
import tech.kayys.aqli.cli.commands.tools.ToolInvocationRunOptions;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StandaloneRunPolicyTest {

    @Test
    void simpleTextEligibilityRejectsOptionsUnsupportedByStandaloneRunners() {
        assertTrue(StandaloneRunPolicy.isSimpleTextRun(simpleTextOptions(
                new SystemPromptRunOptions(null),
                new TextRunOptions(0.2, 0.9, 40, 1.1, false, 128, 0, null),
                new ConversationSessionRunOptions(null),
                new ToolInvocationRunOptions(List.of(), null, List.of()),
                new RetrievalContextRunOptions(List.of(), List.of(), 100, null),
                new VisionInputRunOptions(null, List.of(), false, null, false),
                new OcrOutputRunOptions(false, null, null),
                false,
                false)));

        assertFalse(StandaloneRunPolicy.isSimpleTextRun(simpleTextOptions(
                new SystemPromptRunOptions(null),
                new TextRunOptions(0.2, 0.9, 40, 1.1, false, 128, 0, "root ::= \"text\""),
                new ConversationSessionRunOptions(null),
                new ToolInvocationRunOptions(List.of(), null, List.of()),
                new RetrievalContextRunOptions(List.of(), List.of(), 100, null),
                new VisionInputRunOptions(null, List.of(), false, null, false),
                new OcrOutputRunOptions(false, null, null),
                false,
                false)));
    }

    @Test
    void litertRequiresSimplePromptRunAndCompatibleProvider() {
        assertTrue(StandaloneRunPolicy.shouldUseLiteRtStandalone(false, true, "hello", null, true, true));
        assertTrue(StandaloneRunPolicy.shouldUseLiteRtStandalone(false, true, "hello", "litertlm", true, true));
        assertFalse(StandaloneRunPolicy.shouldUseLiteRtStandalone(true, true, "hello", null, true, true));
        assertFalse(StandaloneRunPolicy.shouldUseLiteRtStandalone(false, false, "hello", null, true, true));
        assertFalse(StandaloneRunPolicy.shouldUseLiteRtStandalone(false, true, " ", null, true, true));
        assertFalse(StandaloneRunPolicy.shouldUseLiteRtStandalone(false, true, "hello", "onnx", true, true));
        assertFalse(StandaloneRunPolicy.shouldUseLiteRtStandalone(false, true, "hello", null, false, true));
        assertFalse(StandaloneRunPolicy.shouldUseLiteRtStandalone(false, true, "hello", null, true, false));
    }

    @Test
    void cachedGemma4AlternateRuntimeRequiresModelReferenceAndNoConflictingPath() {
        assertTrue(StandaloneRunPolicy.shouldUseCachedGemma4LiteRtStandalone(
                true, "gemma4", null, null, null, null, false, true));
        assertTrue(StandaloneRunPolicy.shouldUseCachedGemma4LiteRtStandalone(
                true, "gemma4", "", "", "", "litert", true, true));
        assertFalse(StandaloneRunPolicy.shouldUseCachedGemma4LiteRtStandalone(
                false, "gemma4", null, null, null, null, false, true));
        assertFalse(StandaloneRunPolicy.shouldUseCachedGemma4LiteRtStandalone(
                true, null, null, null, null, null, false, true));
        assertFalse(StandaloneRunPolicy.shouldUseCachedGemma4LiteRtStandalone(
                true, "gemma4", "model.safetensors", null, null, null, false, true));
        assertFalse(StandaloneRunPolicy.shouldUseCachedGemma4LiteRtStandalone(
                true, "gemma4", null, null, null, "onnx", false, true));
        assertFalse(StandaloneRunPolicy.shouldUseCachedGemma4LiteRtStandalone(
                true, "gemma4", null, null, null, "litert", false, false));
    }

    @Test
    void ggufEligibilityHonorsExplicitProviderAndModelSignals() {
        assertTrue(StandaloneRunPolicy.shouldUseGgufStandalone(
                false, "hello", null, false, false, false, false, false,
                false, false, false, false, true));
        assertTrue(StandaloneRunPolicy.shouldUseGgufStandalone(
                false, "hello", "gguf", true, false, false, false, false,
                false, false, false, false, false));
        assertTrue(StandaloneRunPolicy.shouldUseGgufStandalone(
                false, "hello", null, false, false, true, true, true,
                false, false, false, false, false));
        assertFalse(StandaloneRunPolicy.shouldUseGgufStandalone(
                true, "hello", null, false, false, false, false, false,
                false, false, false, false, true));
        assertFalse(StandaloneRunPolicy.shouldUseGgufStandalone(
                false, " ", null, false, false, false, false, false,
                false, false, false, false, true));
        assertFalse(StandaloneRunPolicy.shouldUseGgufStandalone(
                false, "hello", "onnx", false, true, false, false, false,
                true, true, true, true, true));
        assertFalse(StandaloneRunPolicy.shouldUseGgufStandalone(
                false, "hello", null, false, false, true, true, false,
                false, false, false, false, false));
    }

    private static StandaloneRunPolicy.SimpleTextRunOptions simpleTextOptions(
            SystemPromptRunOptions systemPrompt,
            TextRunOptions text,
            ConversationSessionRunOptions conversation,
            ToolInvocationRunOptions tools,
            RetrievalContextRunOptions retrieval,
            VisionInputRunOptions vision,
            OcrOutputRunOptions ocr,
            boolean jsonMode,
            boolean jsonSse) {
        return new StandaloneRunPolicy.SimpleTextRunOptions(
                systemPrompt, text, conversation, tools, retrieval, vision, ocr, jsonMode, jsonSse);
    }
}
