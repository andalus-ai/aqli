package tech.kayys.aqli.cli.commands;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;

import tech.kayys.aqli.cli.commands.route.SafetensorCompatibilityPreflightValidator;

/**
 * Resolves local Safetensors model references used by the {@code run} command.
 */
final class SafetensorRunModelSourceResolver {

    private SafetensorRunModelSourceResolver() {
    }

    static Optional<LocalModelIndex.Entry> findIndexEntry(String modelRef) {
        return LocalModelIndexResolver.findExactFormat(
                modelRef,
                "safetensor",
                (reference, preferredFormat) -> preferredFormat == null
                        ? LocalModelIndex.find(reference)
                        : LocalModelIndex.find(reference, preferredFormat));
    }

    static boolean isSafetensorModelPath(String localPath) {
        Path checkpoint = SafetensorCompatibilityPreflightValidator.resolveCheckpointDirectory(localPath);
        return checkpoint != null
                && SafetensorCompatibilityPreflightValidator.isSafetensorCheckpointDir(checkpoint.toString());
    }

    static Path localCheckpointForConversion(
            String modelDir,
            String modelFile,
            String modelPath,
            String modelId,
            Predicate<String> isGgufPath) {
        for (String reference : new String[] { modelDir, modelFile, modelPath, modelId }) {
            Path checkpoint = SafetensorCompatibilityPreflightValidator.resolveCheckpointDirectory(reference);
            if (isSafetensorCheckpoint(checkpoint)) {
                return checkpoint;
            }
        }

        if (modelId == null || modelId.isBlank() || isGgufPath.test(modelId)) {
            return null;
        }
        try {
            Optional<LocalModelIndex.Entry> indexed = findIndexEntry(modelId);
            if (indexed.isPresent() && LocalModelIndex.find(modelId, "gguf").isEmpty()) {
                Path checkpoint =
                        SafetensorCompatibilityPreflightValidator.resolveCheckpointDirectory(indexed.get().path);
                if (isSafetensorCheckpoint(checkpoint)) {
                    return checkpoint;
                }
            }
        } catch (Exception ignored) {
            // An unresolvable index entry is not a local conversion source.
        }
        return null;
    }

    static boolean requestsSafetensorModel(
            String format,
            String modelDir,
            String modelFile,
            String modelPath,
            String modelId,
            Predicate<String> isGgufPath) {
        if (format != null && format.toLowerCase(Locale.ROOT).contains("safetensor")) {
            return true;
        }
        if (modelDir != null && !modelDir.isBlank()) {
            return true;
        }
        for (String reference : new String[] { modelFile, modelPath, modelId }) {
            if (reference == null || reference.isBlank()) {
                continue;
            }
            String normalizedReference = reference.toLowerCase(Locale.ROOT);
            if (normalizedReference.endsWith(".safetensors")
                    || normalizedReference.endsWith(".safetensor")
                    || SafetensorCompatibilityPreflightValidator.isSafetensorCheckpointDir(reference)) {
                return true;
            }
        }
        if (modelId == null || modelId.isBlank() || isGgufPath.test(modelId)) {
            return false;
        }
        try {
            return findIndexEntry(modelId).isPresent()
                    && LocalModelIndex.find(modelId, "gguf").isEmpty();
        } catch (Exception ignored) {
            return false;
        }
    }

    private static boolean isSafetensorCheckpoint(Path checkpoint) {
        return checkpoint != null
                && SafetensorCompatibilityPreflightValidator.isSafetensorCheckpointDir(checkpoint.toString());
    }
}
