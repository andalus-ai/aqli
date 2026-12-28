package tech.kayys.aqli.cli.commands;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

import tech.kayys.aqli.cli.commands.route.SafetensorCompatibilityPreflightValidator;
import tech.kayys.aqli.sdk.model.PullProgress;
import tech.kayys.aqli.sdk.runtime.AqliRuntime;

/**
 * Applies the CLI model-source precedence before execution-route selection.
 */
final class RunModelSourceResolutionCoordinator {

    record Request(
            String modelId,
            ExplicitModelInputResolver.Options explicitInput,
            boolean quietOutput,
            boolean jsonMode,
            boolean ocrJsonOutput,
            boolean repositoryResolutionAllowed,
            boolean mcpProvider,
            RunModelPreparationResolver.Options preparation) {

        Request {
            Objects.requireNonNull(explicitInput, "explicitInput");
            Objects.requireNonNull(preparation, "preparation");
        }
    }

    record Result(
            String modelId,
            String localPath,
            boolean customModelPathUsed,
            String providerId,
            String format,
            boolean repositoryResolutionSkipped,
            boolean stopped,
            List<String> standardOutput,
            List<String> standardError) {

        Result {
            standardOutput = List.copyOf(standardOutput);
            standardError = List.copyOf(standardError);
        }
    }

    private RunModelSourceResolutionCoordinator() {
    }

    static Result resolve(
            Request request,
            AqliRuntime runtime,
            Function<RunModelPreparationResolver.ModelReference, LocalModelIndex.Entry> repositoryFallback,
            Consumer<PullProgress> progressOutput) {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(runtime, "runtime");
        Objects.requireNonNull(repositoryFallback, "repositoryFallback");
        Objects.requireNonNull(progressOutput, "progressOutput");

        String modelId = request.modelId();
        String localPath = null;
        String providerId = request.explicitInput().providerId();
        String format = request.explicitInput().format();
        boolean customModelPathUsed = false;
        boolean repositoryResolutionSkipped = false;
        List<String> standardOutput = new ArrayList<>();
        List<String> standardError = new ArrayList<>();

        if (request.mcpProvider()) {
            return result(modelId, localPath, false, providerId, format, false, false,
                    standardOutput, standardError);
        }

        ExplicitModelInputResolver.Result explicitInput =
                ExplicitModelInputResolver.resolve(request.explicitInput(), runtime);
        if (!explicitInput.successful()) {
            standardError.add(explicitInput.error());
            return result(modelId, localPath, false, providerId, format, false, true,
                    standardOutput, standardError);
        }
        if (explicitInput.resolved()) {
            modelId = explicitInput.modelId();
            localPath = explicitInput.localPath();
            customModelPathUsed = true;
            providerId = explicitInput.providerId();
            format = explicitInput.format();
            if (!request.quietOutput()) {
                standardOutput.addAll(explicitInput.messages());
            }
        }

        if (!customModelPathUsed && modelId != null && !modelId.isBlank()) {
            LocalModelIndexInputResolver.Result indexedModel =
                    LocalModelIndexInputResolver.resolve(
                            new LocalModelIndexInputResolver.Options(
                                    modelId,
                                    format,
                                    providerId,
                                    request.preparation().providerExplicit(),
                                    request.quietOutput(),
                                    request.jsonMode(),
<<<<<<< HEAD
                                    request.ocrJsonOutput()),
                            LocalModelIndexMetadataInference::providerFor,
                            LocalModelIndexMetadataInference::formatFor);
=======
                                    request.ocrJsonOutput()));
>>>>>>> a76be94c5c9c0bf2db025bb19a6b57f61b2f34b2
            if (indexedModel.disabled()) {
                standardError.addAll(indexedModel.messages());
                return result(modelId, localPath, false, providerId, format, false, true,
                        standardOutput, standardError);
            }
            if (indexedModel.resolved()) {
                modelId = indexedModel.modelId();
                localPath = indexedModel.localPath();
                customModelPathUsed = true;
                providerId = indexedModel.providerId();
                format = indexedModel.format();
                standardOutput.addAll(indexedModel.messages());
            }
        }

        ExplicitModelInputResolver.Options explicitOptions = request.explicitInput();
        if (!customModelPathUsed
                && isBlank(explicitOptions.modelFile())
                && isBlank(explicitOptions.modelDir())
                && isEmpty(explicitOptions.modelPath())) {
            if (!request.repositoryResolutionAllowed()) {
                repositoryResolutionSkipped = true;
            } else {
                RunModelPreparationResolver.Options preparationOptions = withResolvedSource(
                        request.preparation(), modelId, providerId, format);
                String preparationProviderId = providerId;
                RunModelPreparationResolver.Result preparation =
                        RunModelPreparationResolver.resolve(
                                preparationOptions,
                                runtime,
                                repositoryFallback,
<<<<<<< HEAD
                                LocalModelIndexMetadataInference::providerFor,
                                LocalModelIndexMetadataInference::formatFor,
=======
>>>>>>> a76be94c5c9c0bf2db025bb19a6b57f61b2f34b2
                                path -> SafetensorCompatibilityPreflightValidator.detect(
                                        preparationProviderId, path),
                                (reference, selectedProvider) ->
                                        ModelSourceRoutingPolicy.requiresLocalHfRepositoryResolution(
                                                reference, selectedProvider, request.mcpProvider()),
                                progressOutput);
                if (!request.quietOutput()) {
                    standardOutput.add("");
                    standardOutput.addAll(preparation.notices());
                }
                if (preparation.error() != null) {
                    standardError.add("\nError: " + preparation.error());
                    return result(modelId, localPath, false, providerId, format,
                            repositoryResolutionSkipped, true, standardOutput, standardError);
                }
                if (preparation.stopExecution()) {
                    return result(modelId, localPath, false, providerId, format,
                            repositoryResolutionSkipped, true, standardOutput, standardError);
                }
                modelId = preparation.modelId();
                localPath = preparation.localPath();
                customModelPathUsed = preparation.customModelPathUsed();
                providerId = preparation.providerId();
                format = preparation.format();
            }
        }

        return result(modelId, localPath, customModelPathUsed, providerId, format,
                repositoryResolutionSkipped, false, standardOutput, standardError);
    }

    private static RunModelPreparationResolver.Options withResolvedSource(
            RunModelPreparationResolver.Options options,
            String modelId,
            String providerId,
            String format) {
        return new RunModelPreparationResolver.Options(
                modelId,
                options.requestedModelRef(),
                format,
                providerId,
                options.pluginId(),
                options.ggufQuant(),
                options.ggufOutType(),
                options.forceGguf(),
                options.forceRepositoryRefresh(),
                options.providerExplicit(),
                options.quietOutput(),
                options.fallbackModelIds());
    }

    private static Result result(
            String modelId,
            String localPath,
            boolean customModelPathUsed,
            String providerId,
            String format,
            boolean repositoryResolutionSkipped,
            boolean stopped,
            List<String> standardOutput,
            List<String> standardError) {
        return new Result(modelId, localPath, customModelPathUsed, providerId, format,
                repositoryResolutionSkipped, stopped, standardOutput, standardError);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static boolean isEmpty(String value) {
        return value == null || value.isEmpty();
    }
}
