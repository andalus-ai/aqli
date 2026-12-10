package tech.kayys.aqli.cli.commands;

import java.nio.file.Path;
import java.util.Optional;
import java.util.function.IntConsumer;

import tech.kayys.aqli.safetensor.engine.route.DirectSafetensorRoutePolicy;

/** Coordinates the pre-resolution LiteRT and llama.cpp fast-path routes owned by `aqli run`. */
final class RunEarlyFastPathCliHandler {

    record CachedLiteRtRequest(
            boolean routeReportEnabled,
            boolean providerExplicit,
            String requestedProviderId,
            String modelId,
            String modelFile,
            String modelDir,
            String modelPath,
            boolean preferAlternateRuntime,
            StandaloneRunPolicy.SimpleTextRunOptions textOptions,
            String prompt,
            Integer maxTokens,
            Double temperature,
            Integer topK,
            Double topP) {
    }

    record CachedLiteRtResult(boolean handled, String providerId) {
    }

    private RunEarlyFastPathCliHandler() {
    }

    static CachedLiteRtResult tryCachedGemma4LiteRt(
            CachedLiteRtRequest request,
            Runnable onSuccess,
            IntConsumer onFailure) {
        if (request.routeReportEnabled()
                || !StandaloneRunPolicy.shouldUseCachedGemma4LiteRtStandalone(
                        Boolean.parseBoolean(
                                System.getProperty(
                                        "aqli.cli.enable_cached_gemma4_litert_fast_path",
                                        "true")),
                        request.modelId(),
                        request.modelFile(),
                        request.modelDir(),
                        request.modelPath(),
                        request.requestedProviderId(),
                        request.providerExplicit(),
                        StandaloneRunPolicy.isSimpleTextRun(request.textOptions()))) {
            return new CachedLiteRtResult(false, request.requestedProviderId());
        }

        Optional<LocalModelIndex.Entry> indexed =
                SafetensorRunModelSourceResolver.findIndexEntry(request.modelId());
        if (indexed.isEmpty()) {
            return new CachedLiteRtResult(false, request.requestedProviderId());
        }

        DirectSafetensorRoutePolicy.AlternateRuntimeSelection selection =
                DirectSafetensorRoutePolicy.selectCachedGemma4MobileQatLiteRtAlternateRuntime(
                        "safetensor",
                        indexed.get().path,
                        indexed.get().path,
                        request.providerExplicit(),
                        request.preferAlternateRuntime());
        if (!selection.selected()) {
            return new CachedLiteRtResult(false, request.requestedProviderId());
        }

        String[] args = LiteRtStandaloneRunArguments.toArgs(
                selection.localPath(),
                request.prompt(),
                request.maxTokens(),
                request.temperature(),
                request.topK(),
                request.topP());
        boolean handled = StandaloneLiteRtRunExecutor.execute(
                args,
                LiteRtLmStandaloneRunner::run,
                onSuccess,
                onFailure);
        return new CachedLiteRtResult(handled, selection.provider());
    }

    record SafetensorConversionRequest(
            String modelDir,
            String modelFile,
            String modelPath,
            String modelId,
            String ggufQuant,
            String ggufOutType,
            boolean quietOutput) {
    }

    record SafetensorConversionResult(
            boolean successful,
            String modelFile,
            String modelId,
            String modelDir,
            String modelPath,
            String format) {
    }

    static SafetensorConversionResult prepareLlamaCppSafetensor(
            SafetensorConversionRequest request) {
        Path checkpoint =
                SafetensorRunModelSourceResolver.localCheckpointForConversion(
                        request.modelDir(),
                        request.modelFile(),
                        request.modelPath(),
                        request.modelId(),
                        ModelFormatResolver::looksLikeGgufPath);
        if (checkpoint == null) {
            return new SafetensorConversionResult(
                    true,
                    request.modelFile(),
                    request.modelId(),
                    request.modelDir(),
                    request.modelPath(),
                    null);
        }

        String requestedType = request.ggufQuant() != null
                && !request.ggufQuant().isBlank()
                        ? request.ggufQuant()
                        : request.ggufOutType();
        Optional<Path> converted =
                LlamaCppSafetensorConversionCliHandler.convert(
                        checkpoint,
                        requestedType,
                        request.quietOutput());
        if (converted.isEmpty()) {
            return new SafetensorConversionResult(
                    false,
                    request.modelFile(),
                    request.modelId(),
                    request.modelDir(),
                    request.modelPath(),
                    null);
        }

        String convertedPath = converted.get().toString();
        return new SafetensorConversionResult(
                true,
                convertedPath,
                convertedPath,
                null,
                null,
                "gguf");
    }
}
