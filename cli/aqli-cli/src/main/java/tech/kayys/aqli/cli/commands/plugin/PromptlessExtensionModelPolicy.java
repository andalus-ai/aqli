package tech.kayys.aqli.cli.commands.plugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;

public final class PromptlessExtensionModelPolicy {

    private PromptlessExtensionModelPolicy() {
    }

    public static boolean allowsPromptlessRun(String modelReference, String localPath) {
        return isWebWorldReference(modelReference) || isWebWorldReference(localPath);
    }

    private static boolean isWebWorldReference(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        if (value.toLowerCase(Locale.ROOT).contains("webworld")) {
            return true;
        }

        Path path;
        try {
            path = Path.of(value);
        } catch (InvalidPathException error) {
            return false;
        }

        try {
            if (Files.isRegularFile(path)) {
                path = path.getParent();
            }
            if (path == null || !Files.isDirectory(path)) {
                return false;
            }
            if (path.toAbsolutePath().normalize().toString().toLowerCase(Locale.ROOT).contains("webworld")) {
                return true;
            }

            Path readme = path.resolve("README.md");
            if (!Files.isRegularFile(readme)) {
                return false;
            }
            String text = Files.readString(readme).toLowerCase(Locale.ROOT);
            return text.contains("webworld") && text.contains("world model");
        } catch (IOException | SecurityException error) {
            return false;
        }
    }
}
