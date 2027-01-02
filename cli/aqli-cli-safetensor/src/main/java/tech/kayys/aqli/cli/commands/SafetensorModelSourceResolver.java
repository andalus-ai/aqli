package tech.kayys.aqli.cli.commands;

import java.nio.file.Path;
import java.util.Optional;

import tech.kayys.aqli.cli.commands.route.SafetensorArtifactPathPolicy;
import tech.kayys.aqli.cli.commands.run.routing.RunModelPathPolicy;

/**
 * Discovers Safetensors model sources for CLI run preparation.
 *
 * <p>This resolver classifies explicit source hints and resolves local checkpoint
 * locations. It does not choose a provider, engine, or execution route.</p>
 */
final class SafetensorModelSourceResolver {

    record Request(
            String format,
            String modelDirectory,
            String modelFile,
            String modelPath,
            String modelId) {
    }

    private SafetensorModelSourceResolver() {
    }

    /**
     * Returns the local checkpoint selected for a conversion flow, or {@code null}
     * when none of the supplied paths or indexed references identifies one.
     */
    static Path localCheckpointForConversion(Request request) {
        if (request == null) {
            return null;
        }

        for (String reference : new String[] {
                request.modelDirectory(),
                request.modelFile(),
                request.modelPath(),
                request.modelId()
        }) {
            Path checkpoint = RunModelPathPolicy.resolveSafetensorCheckpointPath(reference);
            if (checkpoint != null
                    && SafetensorArtifactPathPolicy.isSafetensorCheckpointDir(
                            checkpoint.toString())) {
                return checkpoint;
            }
        }

        String modelId = request.modelId();
        if (modelId == null || modelId.isBlank() || RunModelPathPolicy.looksLikeGgufPath(modelId)) {
            return null;
        }

        Optional<LocalModelIndex.Entry> indexed = findSafetensorIndexEntry(modelId);
        if (indexed.isEmpty()
                || LocalModelIndexResolver.findExactReference(
                        modelId, "gguf", SafetensorModelSourceResolver::lookupIndex).isPresent()) {
            return null;
        }

        Path checkpoint = RunModelPathPolicy.resolveSafetensorCheckpointPath(indexed.get().path);
        return checkpoint != null
                && SafetensorArtifactPathPolicy.isSafetensorCheckpointDir(checkpoint.toString())
                        ? checkpoint
                        : null;
    }

    /**
     * Cheap source-intent check used before model preparation. An indexed reference
     * is considered Safetensors only when no GGUF entry exists for the same model.
     */
    static boolean requestsSafetensorModel(Request request) {
        if (request == null) {
            return false;
        }
        if ("safetensors".equals(ModelFormatResolver.canonicalFormat(request.format()))) {
            return true;
        }
        if (request.modelDirectory() != null && !request.modelDirectory().isBlank()) {
            return true;
        }

        for (String reference : new String[] {
                request.modelFile(),
                request.modelPath(),
                request.modelId()
        }) {
            if (reference == null || reference.isBlank()) {
                continue;
            }
            if (reference.toLowerCase(java.util.Locale.ROOT).endsWith(".safetensors")
                    || SafetensorArtifactPathPolicy.isSafetensorCheckpointDir(reference)) {
                return true;
            }
        }

        String modelId = request.modelId();
        if (modelId == null || modelId.isBlank() || RunModelPathPolicy.looksLikeGgufPath(modelId)) {
            return false;
        }
        return findSafetensorIndexEntry(modelId).isPresent()
                && LocalModelIndexResolver.findExactReference(
                        modelId, "gguf", SafetensorModelSourceResolver::lookupIndex).isEmpty();
    }

    static Optional<LocalModelIndex.Entry> findSafetensorIndexEntry(String modelRef) {
        return LocalModelIndexResolver.findExactFormat(
                modelRef,
                "safetensor",
                SafetensorModelSourceResolver::lookupIndex);
    }

    private static Optional<LocalModelIndex.Entry> lookupIndex(String reference, String preferredFormat) {
        return preferredFormat == null
                ? LocalModelIndex.find(reference)
                : LocalModelIndex.find(reference, preferredFormat);
    }
}
