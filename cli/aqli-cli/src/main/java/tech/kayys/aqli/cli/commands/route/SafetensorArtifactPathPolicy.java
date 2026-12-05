package tech.kayys.aqli.cli.commands.route;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Recognizes local Safetensors checkpoint directories and weight files.
 *
 * <p>Artifact identity is shared by CLI source resolution and route reporting;
 * it is deliberately separate from compatibility diagnostics.</p>
 */
public final class SafetensorArtifactPathPolicy {

    private SafetensorArtifactPathPolicy() {
    }

    /**
     * Identifies a local Safetensors checkpoint directory with a config and weights.
     */
    public static boolean isSafetensorCheckpointDir(String localPath) {
        if (localPath == null || localPath.isBlank()) {
            return false;
        }
        try {
            Path path = Path.of(localPath);
            if (!Files.isDirectory(path) || !Files.exists(path.resolve("config.json"))) {
                return false;
            }
            return Files.exists(path.resolve("model.safetensors"))
                    || Files.exists(path.resolve("model.safetensor"))
                    || Files.exists(path.resolve("model.safetensors.index.json"));
        } catch (Exception ignored) {
            return false;
        }
    }

    /**
     * Identifies an individual Safetensors weight file.
     */
    public static boolean isSafetensorWeightFile(String localPath) {
        if (localPath == null || localPath.isBlank()) {
            return false;
        }
        try {
            Path path = Path.of(localPath);
            if (!Files.isRegularFile(path)) {
                return false;
            }
            String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
            return name.endsWith(".safetensors") || name.endsWith(".safetensor");
        } catch (Exception ignored) {
            return false;
        }
    }
}
