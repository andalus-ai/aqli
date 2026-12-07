package tech.kayys.aqli.cli.commands;

import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;

import tech.kayys.aqli.sdk.model.ModelResolution;
import tech.kayys.aqli.sdk.model.PullProgress;
import tech.kayys.aqli.sdk.runtime.AqliRuntime;

/**
 * Coordinates SDK model preparation and the CLI's Hugging Face repository fallback.
 *
 * <p>Provider/runtime selection remains with the caller. This class only resolves
 * a requested model into a local artifact and reports preparation outcomes.</p>
 */
final class RunModelPreparationResolver {

    record Options(
            String modelId,
            String requestedModelRef,
            String format,
            String providerId,
            String pluginId,
            String ggufQuant,
            String ggufOutType,
            boolean forceGguf,
            boolean forceRepositoryRefresh,
            boolean providerExplicit,
            boolean quietOutput,
            List<String> fallbackModelIds) {

        Options {
            fallbackModelIds = fallbackModelIds == null ? List.of() : List.copyOf(fallbackModelIds);
        }
    }

    record Result(
            String modelId,
            String localPath,
            boolean customModelPathUsed,
            String providerId,
            String format,
            boolean stopExecution,
            String error,
            List<String> notices) {

        Result {
            notices = List.copyOf(notices);
        }

        boolean successful() {
            return error == null;
        }
    }

    private RunModelPreparationResolver() {
    }

    static Result resolve(
            Options options,
            AqliRuntime runtime,
            Function<ModelReference, LocalModelIndex.Entry> repositoryFallback,
            Function<LocalModelIndex.Entry, String> providerInference,
            Function<LocalModelIndex.Entry, String> formatInference,
            Function<String, String> compatibilityIssueDetector,
            BiPredicate<String, String> localRepositoryRequired,
            Consumer<PullProgress> progressCallback) {
        if (options == null || runtime == null) {
            throw new IllegalArgumentException("model preparation options and runtime are required");
        }

        String modelId = options.modelId();
        String providerId = options.providerId();
        String format = options.format();
        String localPath = null;
        boolean localModelResolved = false;
        java.util.ArrayList<String> notices = new java.util.ArrayList<>();
        String quant = options.ggufQuant() != null
                ? options.ggufQuant()
                : (options.ggufOutType() != null ? options.ggufOutType() : "Q4_K_M");

        ModelResolution resolution;
        try {
            String requestedReference = options.requestedModelRef() != null
                    ? options.requestedModelRef()
                    : modelId;
            boolean forceHuggingFaceRefresh = options.forceRepositoryRefresh()
                    && ModelSourceResolver.huggingFaceRepositoryId(requestedReference) != null;
            resolution = forceHuggingFaceRefresh
                    ? new ModelResolution(modelId, null, null)
                    : runtime.prepareModel(
                            modelId,
                            format,
                            options.pluginId(),
                            options.forceGguf(),
                            quant,
                            options.fallbackModelIds(),
                            progressCallback);
        } catch (Exception preparationFailure) {
            return recoverFromPreparationFailure(
                    options, repositoryFallback, modelId, format, providerId,
                    providerInference, formatInference, notices, preparationFailure);
        }

        modelId = resolution.getModelId();
        if (resolution.getLocalPath() != null) {
            localPath = resolution.getLocalPath();
            localModelResolved = true;
            notices.add("Model ready at: " + displayPath(localPath));
        }

        if (!localModelResolved) {
            try {
                RunModelPreparationFallbackResolver.Result fallback =
                        RunModelPreparationFallbackResolver.resolve(
                                options, repositoryFallback, modelId, format, providerId,
                                providerInference, formatInference);
                if (fallback.resolved()) {
                    modelId = fallback.modelId();
                    localPath = fallback.localPath();
                    localModelResolved = true;
                    providerId = fallback.providerId();
                    format = fallback.format();
                    notices.add("Model ready at: " + displayPath(localPath));
                } else if (localRepositoryRequired.test(options.requestedModelRef(), providerId)) {
                    return result(modelId, localPath, false, providerId, format, true, null, notices);
                }
            } catch (Exception fallbackFailure) {
                return result(modelId, localPath, false, providerId, format, true,
                        "Failed to prepare model: " + fallbackFailure.getMessage(), notices);
            }
        }

        String notice = resolution.getNotice();
        if (notice != null && !notice.isBlank()) {
            String compatibilityIssue = compatibilityIssueDetector.apply(localPath);
            boolean staleGemma4Notice = notice.contains("Gemma4 multimodal text checkpoints")
                    && compatibilityIssue == null;
            if (!staleGemma4Notice) {
                notices.add(notice);
            }
        }
        if (providerId == null || providerId.isBlank()) {
            providerId = resolution.getProviderId();
        }
        return result(modelId, localPath, localModelResolved, providerId, format, false, null, notices);
    }

    private static Result recoverFromPreparationFailure(
            Options options,
            Function<ModelReference, LocalModelIndex.Entry> repositoryFallback,
            String modelId,
            String format,
            String providerId,
            Function<LocalModelIndex.Entry, String> providerInference,
            Function<LocalModelIndex.Entry, String> formatInference,
            List<String> notices,
            Exception preparationFailure) {
        try {
            RunModelPreparationFallbackResolver.Result fallback =
                    RunModelPreparationFallbackResolver.resolve(
                            options, repositoryFallback, modelId, format, providerId,
                            providerInference, formatInference);
            if (fallback.resolved()) {
                notices.add("Model ready at: " + displayPath(fallback.localPath()));
                return result(
                        fallback.modelId(), fallback.localPath(), true,
                        fallback.providerId(), fallback.format(), false, null, notices);
            }
        } catch (Exception fallbackFailure) {
            return result(modelId, null, false, providerId, format, true,
                    "Failed to prepare model: " + fallbackFailure.getMessage(), notices);
        }
        return result(modelId, null, false, providerId, format, true,
                "Failed to prepare model: " + preparationFailure.getMessage(), notices);
    }

    private static String displayPath(String path) {
        String displayPath = path;
        String userHome = System.getProperty("user.home");
        if (userHome != null && displayPath.startsWith(userHome)) {
            displayPath = "~" + displayPath.substring(userHome.length());
        }
        return displayPath;
    }

    private static Result result(
            String modelId,
            String localPath,
            boolean localModelResolved,
            String providerId,
            String format,
            boolean stopExecution,
            String error,
            List<String> notices) {
        return new Result(modelId, localPath, localModelResolved, providerId, format, stopExecution, error, notices);
    }

    record ModelReference(String modelId, String preferredFormat) {
    }
}
