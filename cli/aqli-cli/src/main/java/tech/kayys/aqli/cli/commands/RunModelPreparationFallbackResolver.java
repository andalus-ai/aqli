package tech.kayys.aqli.cli.commands;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Function;

/**
 * Resolves an already-downloaded local artifact when SDK model preparation
 * does not return a usable path.
 *
 * <p>This policy is shared by the normal preparation path and its recovery
 * path. Repository acquisition itself remains supplied by the caller.</p>
 */
final class RunModelPreparationFallbackResolver {

    record Result(String modelId, String localPath, String providerId, String format, boolean resolved) {
    }

    private RunModelPreparationFallbackResolver() {
    }

    static Result resolve(
            RunModelPreparationResolver.Options options,
            Function<RunModelPreparationResolver.ModelReference, LocalModelIndex.Entry> repositoryFallback,
            String modelId,
            String format,
            String providerId,
            Function<LocalModelIndex.Entry, String> providerInference,
            Function<LocalModelIndex.Entry, String> formatInference) {
        LocalModelIndex.Entry entry = findRepositoryFallback(options, repositoryFallback, modelId, format, providerId);
        if (!isUsable(entry)) {
            return new Result(modelId, null, providerId, format, false);
        }

        String localPath = Path.of(entry.path).toAbsolutePath().toString();
        String resolvedModelId = localPath;
        String resolvedProviderId = providerId;
        String resolvedFormat = format;
        if (!options.providerExplicit()) {
            String inferred = providerInference.apply(entry);
            if (inferred != null && !inferred.isBlank()) {
                resolvedProviderId = inferred;
            }
        }
        if (resolvedFormat == null || resolvedFormat.isBlank()) {
            resolvedFormat = formatInference.apply(entry);
        }
        return new Result(resolvedModelId, localPath, resolvedProviderId, resolvedFormat, true);
    }

    private static LocalModelIndex.Entry findRepositoryFallback(
            RunModelPreparationResolver.Options options,
            Function<RunModelPreparationResolver.ModelReference, LocalModelIndex.Entry> repositoryFallback,
            String modelId,
            String format,
            String providerId) {
        String reference = options.requestedModelRef() != null ? options.requestedModelRef() : modelId;
        String preferredFormat = ModelFormatResolver.preferredLocalIndexFormat(
                options.requestedModelRef(), format, providerId);
        return repositoryFallback.apply(new RunModelPreparationResolver.ModelReference(reference, preferredFormat));
    }

    private static boolean isUsable(LocalModelIndex.Entry entry) {
        return entry != null && entry.path != null && !entry.path.isBlank() && Files.exists(Path.of(entry.path));
    }
}
