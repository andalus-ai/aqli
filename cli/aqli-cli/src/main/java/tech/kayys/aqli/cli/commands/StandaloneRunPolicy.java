package tech.kayys.aqli.cli.commands;

import java.util.Collection;
import java.util.Locale;
import java.util.Objects;

import tech.kayys.aqli.cli.commands.conversation.SystemPromptRunOptions;
import tech.kayys.aqli.cli.commands.image.VisionInputRunOptions;
import tech.kayys.aqli.cli.commands.ocr.OcrOutputRunOptions;
import tech.kayys.aqli.cli.commands.retrieval.RetrievalContextRunOptions;
import tech.kayys.aqli.cli.commands.session.ConversationSessionRunOptions;
import tech.kayys.aqli.cli.commands.text.TextRunOptions;
import tech.kayys.aqli.cli.commands.tools.ToolInvocationRunOptions;

/**
 * Pure eligibility rules for the optional standalone inference routes.
 *
 * <p>This class deliberately owns routing policy only. Argument construction,
 * model resolution, execution, and fallback handling remain with the
 * format-specific standalone runners and the full CLI.</p>
 */
final class StandaloneRunPolicy {
    private StandaloneRunPolicy() {
    }

    record SimpleTextRunOptions(
            SystemPromptRunOptions systemPrompt,
            TextRunOptions text,
            ConversationSessionRunOptions conversation,
            ToolInvocationRunOptions tools,
            RetrievalContextRunOptions retrieval,
            VisionInputRunOptions vision,
            OcrOutputRunOptions ocr,
            boolean jsonMode,
            boolean jsonSse) {

        SimpleTextRunOptions {
            Objects.requireNonNull(systemPrompt, "systemPrompt");
            Objects.requireNonNull(text, "text");
            Objects.requireNonNull(conversation, "conversation");
            Objects.requireNonNull(tools, "tools");
            Objects.requireNonNull(retrieval, "retrieval");
            Objects.requireNonNull(vision, "vision");
            Objects.requireNonNull(ocr, "ocr");
        }
    }

    static boolean isSimpleTextRun(SimpleTextRunOptions options) {
        Objects.requireNonNull(options, "options");
        return isBlank(options.systemPrompt().systemPrompt())
                && isBlank(options.text().grammar())
                && isBlank(options.conversation().sessionId())
                && isBlank(options.tools().toolChoice())
                && isBlank(options.retrieval().embeddingModel())
                && isBlank(options.vision().inputImagePath())
                && isEmpty(options.tools().toolFiles())
                && isEmpty(options.tools().mcpTools())
                && isEmpty(options.retrieval().contexts())
                && isEmpty(options.retrieval().files())
                && isEmpty(options.vision().inputImagePaths())
                && !options.jsonMode()
                && !options.jsonSse()
                && !options.vision().ocrMode()
                && !options.ocr().structuredJson()
                && isBlank(options.ocr().jsonOutputPath())
                && isBlank(options.ocr().overlayOutputPath());
    }

    static boolean shouldUseLiteRtStandalone(
            boolean routeReportJson,
            boolean enabled,
            String prompt,
            String providerId,
            boolean liteRtModelPath,
            boolean simpleTextRun) {
        return !routeReportJson
                && enabled
                && hasPrompt(prompt)
                && isUnspecifiedOrLiteRtProvider(providerId)
                && liteRtModelPath
                && simpleTextRun;
    }

    static boolean shouldUseCachedGemma4LiteRtStandalone(
            boolean enabled,
            String modelId,
            String modelFile,
            String modelDir,
            String modelPath,
            String requestedProviderId,
            boolean providerExplicit,
            boolean simpleTextRun) {
        return enabled
                && hasPrompt(modelId)
                && isBlank(modelFile)
                && isBlank(modelDir)
                && (modelPath == null || modelPath.isEmpty())
                && isUnspecifiedOrLiteRtProvider(requestedProviderId)
                && (!providerExplicit || isLiteRtProvider(requestedProviderId))
                && simpleTextRun;
    }

    static boolean shouldUseGgufStandalone(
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
        if (routeReportJson || !hasPrompt(prompt)) {
            return false;
        }
        if (!isBlank(providerId) && !ggufProvider) {
            return false;
        }
        return ggufProvider
                || ggufPlugin
                || (explicitGgufEngine && (!safetensorModel || explicitLlamaCppEngine))
                || forceGguf
                || ggufFormat
                || ggufModelFile
                || ggufModelPath
                || ggufModelId;
    }

    private static boolean hasPrompt(String value) {
        return value != null && !value.isBlank();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static boolean isEmpty(Collection<?> values) {
        return values == null || values.isEmpty();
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
}
