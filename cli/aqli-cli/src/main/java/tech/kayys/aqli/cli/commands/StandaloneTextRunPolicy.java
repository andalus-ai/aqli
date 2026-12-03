package tech.kayys.aqli.cli.commands;

/**
 * Eligibility policy for standalone runners that support only a plain text prompt.
 *
 * <p>The request is a snapshot of already-parsed CLI intent. This policy has no
 * dependency on Picocli, model loading, filesystem access, or a concrete runner.</p>
 */
final class StandaloneTextRunPolicy {

    private StandaloneTextRunPolicy() {
    }

    static boolean isEligible(Request request) {
        return isBlank(request.systemPrompt())
                && isBlank(request.grammar())
                && isBlank(request.sessionId())
                && isBlank(request.toolChoice())
                && isBlank(request.embeddingModel())
                && isBlank(request.inputImagePath())
                && request.noToolFiles()
                && request.noMcpTools()
                && request.noRetrievalContexts()
                && request.noRetrievalFiles()
                && request.noInputImagePaths()
                && !request.jsonOutput()
                && !request.openAiSse()
                && !request.ocrMode()
                && !request.structuredJson()
                && isBlank(request.jsonOutputPath())
                && isBlank(request.overlayOutputPath());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    record Request(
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
    }
}
