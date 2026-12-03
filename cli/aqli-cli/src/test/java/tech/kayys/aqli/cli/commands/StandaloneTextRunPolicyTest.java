package tech.kayys.aqli.cli.commands;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StandaloneTextRunPolicyTest {

    @Test
    void acceptsPlainTextRunWithNoAdvancedOptions() {
        assertTrue(StandaloneTextRunPolicy.isEligible(new RequestBuilder().build()));
    }

    @Test
    void rejectsSystemPromptGrammarSessionAndToolChoice() {
        assertFalse(StandaloneTextRunPolicy.isEligible(new RequestBuilder().systemPrompt("system").build()));
        assertFalse(StandaloneTextRunPolicy.isEligible(new RequestBuilder().grammar("grammar").build()));
        assertFalse(StandaloneTextRunPolicy.isEligible(new RequestBuilder().sessionId("session").build()));
        assertFalse(StandaloneTextRunPolicy.isEligible(new RequestBuilder().toolChoice("required").build()));
    }

    @Test
    void rejectsRetrievalAndImageInputs() {
        assertFalse(StandaloneTextRunPolicy.isEligible(new RequestBuilder().embeddingModel("embed").build()));
        assertFalse(StandaloneTextRunPolicy.isEligible(new RequestBuilder().inputImagePath("image.png").build()));
        assertFalse(StandaloneTextRunPolicy.isEligible(new RequestBuilder().noToolFiles(false).build()));
        assertFalse(StandaloneTextRunPolicy.isEligible(new RequestBuilder().noMcpTools(false).build()));
        assertFalse(StandaloneTextRunPolicy.isEligible(new RequestBuilder().noRetrievalContexts(false).build()));
        assertFalse(StandaloneTextRunPolicy.isEligible(new RequestBuilder().noRetrievalFiles(false).build()));
        assertFalse(StandaloneTextRunPolicy.isEligible(new RequestBuilder().noInputImagePaths(false).build()));
    }

    @Test
    void rejectsStructuredDeliveryAndOcrOptions() {
        assertFalse(StandaloneTextRunPolicy.isEligible(new RequestBuilder().jsonOutput(true).build()));
        assertFalse(StandaloneTextRunPolicy.isEligible(new RequestBuilder().openAiSse(true).build()));
        assertFalse(StandaloneTextRunPolicy.isEligible(new RequestBuilder().ocrMode(true).build()));
        assertFalse(StandaloneTextRunPolicy.isEligible(new RequestBuilder().structuredJson(true).build()));
        assertFalse(StandaloneTextRunPolicy.isEligible(new RequestBuilder().jsonOutputPath("result.json").build()));
        assertFalse(StandaloneTextRunPolicy.isEligible(new RequestBuilder().overlayOutputPath("overlay.png").build()));
    }

    private static final class RequestBuilder {
        private String systemPrompt;
        private String grammar;
        private String sessionId;
        private String toolChoice;
        private String embeddingModel;
        private String inputImagePath;
        private boolean noToolFiles = true;
        private boolean noMcpTools = true;
        private boolean noRetrievalContexts = true;
        private boolean noRetrievalFiles = true;
        private boolean noInputImagePaths = true;
        private boolean jsonOutput;
        private boolean openAiSse;
        private boolean ocrMode;
        private boolean structuredJson;
        private String jsonOutputPath;
        private String overlayOutputPath;

        RequestBuilder systemPrompt(String value) { systemPrompt = value; return this; }
        RequestBuilder grammar(String value) { grammar = value; return this; }
        RequestBuilder sessionId(String value) { sessionId = value; return this; }
        RequestBuilder toolChoice(String value) { toolChoice = value; return this; }
        RequestBuilder embeddingModel(String value) { embeddingModel = value; return this; }
        RequestBuilder inputImagePath(String value) { inputImagePath = value; return this; }
        RequestBuilder noToolFiles(boolean value) { noToolFiles = value; return this; }
        RequestBuilder noMcpTools(boolean value) { noMcpTools = value; return this; }
        RequestBuilder noRetrievalContexts(boolean value) { noRetrievalContexts = value; return this; }
        RequestBuilder noRetrievalFiles(boolean value) { noRetrievalFiles = value; return this; }
        RequestBuilder noInputImagePaths(boolean value) { noInputImagePaths = value; return this; }
        RequestBuilder jsonOutput(boolean value) { jsonOutput = value; return this; }
        RequestBuilder openAiSse(boolean value) { openAiSse = value; return this; }
        RequestBuilder ocrMode(boolean value) { ocrMode = value; return this; }
        RequestBuilder structuredJson(boolean value) { structuredJson = value; return this; }
        RequestBuilder jsonOutputPath(String value) { jsonOutputPath = value; return this; }
        RequestBuilder overlayOutputPath(String value) { overlayOutputPath = value; return this; }

        StandaloneTextRunPolicy.Request build() {
            return new StandaloneTextRunPolicy.Request(systemPrompt, grammar, sessionId, toolChoice,
                    embeddingModel, inputImagePath, noToolFiles, noMcpTools, noRetrievalContexts,
                    noRetrievalFiles, noInputImagePaths, jsonOutput, openAiSse, ocrMode,
                    structuredJson, jsonOutputPath, overlayOutputPath);
        }
    }
}
