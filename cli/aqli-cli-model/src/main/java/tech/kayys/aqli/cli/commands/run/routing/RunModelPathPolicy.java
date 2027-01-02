package tech.kayys.aqli.cli.commands.run.routing;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;

import tech.kayys.aqli.cli.commands.route.SafetensorArtifactPathPolicy;

/**
 * Resolves CLI model references and normalizes run-specific format options.
 *
 * <p>This policy does not download, convert, load, or execute models. It keeps
 * local-path recognition and CLI option aliases out of the command coordinator.</p>
 */
public final class RunModelPathPolicy {

    private RunModelPathPolicy() {
    }

    public static boolean shouldUseLocalModelPath(String providerId, String localPath) {
        if (localPath == null || localPath.isBlank() || providerId == null || providerId.isBlank()) {
            return false;
        }
        String normalized = providerId.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "safetensor", "gguf", "native", "litert", "onnx", "libtorch" -> true;
            default -> false;
        };
    }

    /**
     * Resolves an existing local path without imposing file-versus-directory policy.
     *
     * <p>Callers retain responsibility for deciding whether the path must be a file,
     * a directory, or either. Relative paths remain relative so explicit-input
     * resolution can preserve its established absolute-path presentation.</p>
     *
     * @param reference user-supplied local path
     * @return the parsed path when it exists, otherwise {@code null}
     */
    public static Path resolveExistingLocalPath(String reference) {
        if (reference == null || reference.isBlank()) {
            return null;
        }
        try {
            Path path = Path.of(reference);
            return Files.exists(path) ? path : null;
        } catch (InvalidPathException ignored) {
            return null;
        }
    }

    /**
     * Resolves a local Safetensors file or directory to its checkpoint directory.
     * Returns {@code null} for remote references, missing paths, and unrelated files.
     */
    public static Path resolveSafetensorCheckpointPath(String localPath) {
        if (localPath == null || localPath.isBlank()) {
            return null;
        }
        try {
            Path path = Path.of(localPath).toAbsolutePath().normalize();
            if (Files.isDirectory(path)) {
                return path;
            }
            if (!Files.isRegularFile(path)) {
                return null;
            }
            String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
            if (!name.endsWith(".safetensors") && !name.endsWith(".safetensor")) {
                return null;
            }
            Path parent = path.getParent();
            return parent != null && Files.isDirectory(parent) ? parent : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    public static boolean isSafetensorModelPath(String localPath) {
        Path checkpoint = resolveSafetensorCheckpointPath(localPath);
        return checkpoint != null
                && SafetensorArtifactPathPolicy.isSafetensorCheckpointDir(checkpoint.toString());
    }

    public static boolean looksLikeGgufPath(String value) {
        return value != null && value.trim().toLowerCase(Locale.ROOT).endsWith(".gguf");
    }

    public static String effectiveQuantizationStrategy(String raw) {
        String normalized = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "turbo" -> "bnb";
            case "gptq", "autoround" -> "int4";
            default -> normalized;
        };
    }

    public static String effectiveKvQuantization(String raw) {
        String normalized = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "", "none" -> "off";
            case "int8", "int4" -> normalized;
            case "turbo" -> "int4";
            default -> normalized;
        };
    }
}
