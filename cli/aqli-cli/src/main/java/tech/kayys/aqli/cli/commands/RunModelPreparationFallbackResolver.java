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
<<<<<<< HEAD
            String providerId,
            Function<LocalModelIndex.Entry, String> providerInference,
            Function<LocalModelIndex.Entry, String> formatInference) {
=======
            String providerId) {
>>>>>>> a76be94c5c9c0bf2db025bb19a6b57f61b2f34b2
        LocalModelIndex.Entry entry = findRepositoryFallback(options, repositoryFallback, modelId, format, providerId);
        if (!isUsable(entry)) {
            return new Result(modelId, null, providerId, format, false);
        }

        String localPath = Path.of(entry.path).toAbsolutePath().toString();
<<<<<<< HEAD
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
=======
        LocalModelIndexMetadataInference.Result metadata = LocalModelIndexMetadataInference.resolve(
                entry, providerId, format, options.providerExplicit());
        return new Result(localPath, localPath, metadata.providerId(), metadata.format(), true);
>>>>>>> a76be94c5c9c0bf2db025bb19a6b57f61b2f34b2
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
