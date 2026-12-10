package tech.kayys.aqli.cli.commands;

/**
 * GGUF-specific eligibility for handing a simple inference request to the
 * standalone GGUF runner.
 *
 * <p>The request is a snapshot of already-resolved CLI intent. This policy
 * deliberately does not inspect Picocli state, the filesystem, plugins, or
 * model indexes; callers resolve those facts before invoking it.</p>
 */
final class GgufStandaloneRunPolicy {

    private GgufStandaloneRunPolicy() {
    }

    static boolean shouldUse(Request request) {
        if (request.routeReportJson() || !hasPrompt(request.prompt())) {
            return false;
        }
        if (!isBlank(request.providerId()) && !request.ggufProvider()) {
            return false;
        }
        return request.ggufProvider()
                || request.ggufPlugin()
                || (request.explicitGgufEngine()
                        && (!request.safetensorModel() || request.explicitLlamaCppEngine()))
                || request.forceGguf()
                || request.ggufFormat()
                || request.ggufModelFile()
                || request.ggufModelPath()
                || request.ggufModelId();
    }

    private static boolean hasPrompt(String value) {
        return value != null && !value.isBlank();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    record Request(
            boolean routeReportJson,
            String prompt,
            String providerId,
            boolean ggufProvider,
            boolean ggufPlugin,
            boolean explicitGgufEngine,
            boolean safetensorModel,
            boolean explicitLlamaCppEngine,
            boolean forceGguf,
            boolean ggufFormat,
            boolean ggufModelFile,
            boolean ggufModelPath,
            boolean ggufModelId) {
    }
}
