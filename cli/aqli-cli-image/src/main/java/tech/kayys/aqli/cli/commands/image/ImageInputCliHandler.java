package tech.kayys.aqli.cli.commands.image;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Normalizes and validates image paths supplied to the {@code run} CLI command. */
public final class ImageInputCliHandler {

    private ImageInputCliHandler() {
    }

    public static List<String> normalizedPaths(VisionInputRunOptions options) {
        if (options == null) {
            throw new IllegalArgumentException("vision input options are required");
        }

        List<String> images = new ArrayList<>();
        addImage(images, options.inputImagePath());
        for (String image : options.inputImagePaths()) {
            addImage(images, image);
        }
        return List.copyOf(images);
    }

    public static List<String> validationErrors(List<String> images) {
        if (images == null) {
            throw new IllegalArgumentException("image paths are required");
        }

        List<String> errors = new ArrayList<>();
        for (String image : images) {
            if (!Files.isRegularFile(Path.of(image))) {
                errors.add("Error: input image not found: " + image);
            }
        }
        return List.copyOf(errors);
    }

    private static void addImage(List<String> images, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        Path path = expandCliPath(value.trim()).toAbsolutePath().normalize();
        String normalized = path.toString();
        if (!images.contains(normalized)) {
            images.add(normalized);
        }
    }

    private static Path expandCliPath(String value) {
        if (value == null || value.isBlank()) {
            return Path.of("");
        }
        if (value.equals("~")) {
            return Path.of(System.getProperty("user.home", "~"));
        }
        if (value.startsWith("~/") || value.startsWith("~\\")) {
            return Path.of(System.getProperty("user.home", "~")).resolve(value.substring(2));
        }
        return Path.of(value);
    }
}
