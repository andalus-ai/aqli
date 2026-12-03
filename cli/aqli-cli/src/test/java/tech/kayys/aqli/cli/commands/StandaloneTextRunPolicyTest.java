package tech.kayys.aqli.cli.commands;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StandaloneTextRunPolicyTest {

    @Test
    void acceptsPlainTextRunWithNoAdvancedOptions() {
        assertTrue(StandaloneTextRunPolicy.isEligible(request().toRequest()));
    }

    @Test
    void rejectsSystemPromptGrammarSessionAndToolChoice() {
        assertFalse(StandaloneTextRunPolicy.isEligible(request().withSystemPrompt("system").toRequest()));
        assertFalse(StandaloneTextRunPolicy.isEligible(request().withGrammar("grammar").toRequest()));
        assertFalse(StandaloneTextRunPolicy.isEligible(request().withSessionId("session").toRequest()));
        assertFalse(StandaloneTextRunPolicy.isEligible(request().withToolChoice("required").toRequest()));
    }

    @Test
    void rejectsRetrievalAndImageInputs() {
        assertFalse(StandaloneTextRunPolicy.isEligible(request().withEmbeddingModel("embed").toRequest()));
        assertFalse(StandaloneTextRunPolicy.isEligible(request().withInputImagePath("image.png").toRequest()));
        assertFalse(StandaloneTextRunPolicy.isEligible(request().withNoToolFiles(false).toRequest()));
        assertFalse(StandaloneTextRunPolicy.isEligible(request().withNoMcpTools(false).toRequest()));
        assertFalse(StandaloneTextRunPolicy.isEligible(request().withNoRetrievalContexts(false).toRequest()));
        assertFalse(StandaloneTextRunPolicy.isEligible(request().withNoRetrievalFiles(false).toRequest()));
        assertFalse(StandaloneTextRunPolicy.isEligible(request().withNoInputImagePaths(false).toRequest()));
    }

    @Test
    void rejectsStructuredDeliveryAndOcrOptions() {
        assertFalse(StandaloneTextRunPolicy.isEligible(request().withJsonOutput(true).toRequest()));
        assertFalse(StandaloneTextRunPolicy.isEligible(request().withOpenAiSse(true).toRequest()));
        assertFalse(StandaloneTextRunPolicy.isEligible(request().withOcrMode(true).toRequest()));
        assertFalse(StandaloneTextRunPolicy.isEligible(request().withStructuredJson(true).toRequest()));
        assertFalse(StandaloneTextRunPolicy.isEligible(request().withJsonOutputPath("result.json").toRequest()));
        assertFalse(StandaloneTextRunPolicy.isEligible(request().withOverlayOutputPath("overlay.png").toRequest()));
    }

    private static TestRequest request() {
        return new TestRequest(null, null, null, null, null, null,
                true, true, true, true, true,
                false, false, false, false, null, null);
    }

    private record TestRequest(
            String systemPrompt,
            String grammar,
            String sessionId,
            String toolChoice,
            String embeddingModel,
            String inputImagePath,
            boolean noToolFiles,
            boolean noMcpTools,
            boolean noRetrievalContexts,
            boolean noRetrievalFiles,
            boolean noInputImagePaths,
            boolean jsonOutput,
            boolean openAiSse,
            boolean ocrMode,
            boolean structuredJson,
            String jsonOutputPath,
            String overlayOutputPath) {

        StandaloneTextRunPolicy.Request toRequest() {
            return new StandaloneTextRunPolicy.Request(systemPrompt, grammar, sessionId, toolChoice,
                    embeddingModel, inputImagePath, noToolFiles, noMcpTools, noRetrievalContexts,
                    noRetrievalFiles, noInputImagePaths, jsonOutput, openAiSse, ocrMode,
                    structuredJson, jsonOutputPath, overlayOutputPath);
        }

        TestRequest withSystemPrompt(String value) { return new TestRequest(value, grammar, sessionId, toolChoice, embeddingModel, inputImagePath, noToolFiles, noMcpTools, noRetrievalContexts, noRetrievalFiles, noInputImagePaths, jsonOutput, openAiSse, ocrMode, structuredJson, jsonOutputPath, overlayOutputPath); }
        TestRequest withGrammar(String value) { return new TestRequest(systemPrompt, value, sessionId, toolChoice, embeddingModel, inputImagePath, noToolFiles, noMcpTools, noRetrievalContexts, noRetrievalFiles, noInputImagePaths, jsonOutput, openAiSse, ocrMode, structuredJson, jsonOutputPath, overlayOutputPath); }
        TestRequest withSessionId(String value) { return new TestRequest(systemPrompt, grammar, value, toolChoice, embeddingModel, inputImagePath, noToolFiles, noMcpTools, noRetrievalContexts, noRetrievalFiles, noInputImagePaths, jsonOutput, openAiSse, ocrMode, structuredJson, jsonOutputPath, overlayOutputPath); }
        TestRequest withToolChoice(String value) { return new TestRequest(systemPrompt, grammar, sessionId, value, embeddingModel, inputImagePath, noToolFiles, noMcpTools, noRetrievalContexts, noRetrievalFiles, noInputImagePaths, jsonOutput, openAiSse, ocrMode, structuredJson, jsonOutputPath, overlayOutputPath); }
        TestRequest withEmbeddingModel(String value) { return new TestRequest(systemPrompt, grammar, sessionId, toolChoice, value, inputImagePath, noToolFiles, noMcpTools, noRetrievalContexts, noRetrievalFiles, noInputImagePaths, jsonOutput, openAiSse, ocrMode, structuredJson, jsonOutputPath, overlayOutputPath); }
        TestRequest withInputImagePath(String value) { return new TestRequest(systemPrompt, grammar, sessionId, toolChoice, embeddingModel, value, noToolFiles, noMcpTools, noRetrievalContexts, noRetrievalFiles, noInputImagePaths, jsonOutput, openAiSse, ocrMode, structuredJson, jsonOutputPath, overlayOutputPath); }
        TestRequest withNoToolFiles(boolean value) { return new TestRequest(systemPrompt, grammar, sessionId, toolChoice, embeddingModel, inputImagePath, value, noMcpTools, noRetrievalContexts, noRetrievalFiles, noInputImagePaths, jsonOutput, openAiSse, ocrMode, structuredJson, jsonOutputPath, overlayOutputPath); }
        TestRequest withNoMcpTools(boolean value) { return new TestRequest(systemPrompt, grammar, sessionId, toolChoice, embeddingModel, inputImagePath, noToolFiles, value, noRetrievalContexts, noRetrievalFiles, noInputImagePaths, jsonOutput, openAiSse, ocrMode, structuredJson, jsonOutputPath, overlayOutputPath); }
        TestRequest withNoRetrievalContexts(boolean value) { return new TestRequest(systemPrompt, grammar, sessionId, toolChoice, embeddingModel, inputImagePath, noToolFiles, noMcpTools, value, noRetrievalFiles, noInputImagePaths, jsonOutput, openAiSse, ocrMode, structuredJson, jsonOutputPath, overlayOutputPath); }
        TestRequest withNoRetrievalFiles(boolean value) { return new TestRequest(systemPrompt, grammar, sessionId, toolChoice, embeddingModel, inputImagePath, noToolFiles, noMcpTools, noRetrievalContexts, value, noInputImagePaths, jsonOutput, openAiSse, ocrMode, structuredJson, jsonOutputPath, overlayOutputPath); }
        TestRequest withNoInputImagePaths(boolean value) { return new TestRequest(systemPrompt, grammar, sessionId, toolChoice, embeddingModel, inputImagePath, noToolFiles, noMcpTools, noRetrievalContexts, noRetrievalFiles, value, jsonOutput, openAiSse, ocrMode, structuredJson, jsonOutputPath, overlayOutputPath); }
        TestRequest withJsonOutput(boolean value) { return new TestRequest(systemPrompt, grammar, sessionId, toolChoice, embeddingModel, inputImagePath, noToolFiles, noMcpTools, noRetrievalContexts, noRetrievalFiles, noInputImagePaths, value, openAiSse, ocrMode, structuredJson, jsonOutputPath, overlayOutputPath); }
        TestRequest withOpenAiSse(boolean value) { return new TestRequest(systemPrompt, grammar, sessionId, toolChoice, embeddingModel, inputImagePath, noToolFiles, noMcpTools, noRetrievalContexts, noRetrievalFiles, noInputImagePaths, jsonOutput, value, ocrMode, structuredJson, jsonOutputPath, overlayOutputPath); }
        TestRequest withOcrMode(boolean value) { return new TestRequest(systemPrompt, grammar, sessionId, toolChoice, embeddingModel, inputImagePath, noToolFiles, noMcpTools, noRetrievalContexts, noRetrievalFiles, noInputImagePaths, jsonOutput, openAiSse, value, structuredJson, jsonOutputPath, overlayOutputPath); }
        TestRequest withStructuredJson(boolean value) { return new TestRequest(systemPrompt, grammar, sessionId, toolChoice, embeddingModel, inputImagePath, noToolFiles, noMcpTools, noRetrievalContexts, noRetrievalFiles, noInputImagePaths, jsonOutput, openAiSse, ocrMode, value, jsonOutputPath, overlayOutputPath); }
        TestRequest withJsonOutputPath(String value) { return new TestRequest(systemPrompt, grammar, sessionId, toolChoice, embeddingModel, inputImagePath, noToolFiles, noMcpTools, noRetrievalContexts, noRetrievalFiles, noInputImagePaths, jsonOutput, openAiSse, ocrMode, structuredJson, value, overlayOutputPath); }
        TestRequest withOverlayOutputPath(String value) { return new TestRequest(systemPrompt, grammar, sessionId, toolChoice, embeddingModel, inputImagePath, noToolFiles, noMcpTools, noRetrievalContexts, noRetrievalFiles, noInputImagePaths, jsonOutput, openAiSse, ocrMode, structuredJson, jsonOutputPath, value); }
    }
}
