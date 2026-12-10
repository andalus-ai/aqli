package tech.kayys.aqli.cli.commands.image;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ImageInputCliHandlerTest {

    @TempDir
    Path tempDir;

    @Test
    void normalizesAndDeduplicatesSingleAndRepeatedImageOptions() throws Exception {
        Path image = Files.writeString(tempDir.resolve("input.png"), "image");
        VisionInputRunOptions options = new VisionInputRunOptions(
                image.toString(),
                List.of(image.toString(), "  ", ""),
                false,
                null,
                false);

        assertEquals(
                List.of(image.toAbsolutePath().normalize().toString()),
                ImageInputCliHandler.normalizedPaths(options));
    }

    @Test
    void reportsMissingImagesButAcceptsRegularFiles() throws Exception {
        Path image = Files.writeString(tempDir.resolve("input.png"), "image");
        List<String> images = List.of(
                image.toAbsolutePath().normalize().toString(),
                tempDir.resolve("missing.png").toAbsolutePath().normalize().toString());

        assertEquals(
                List.of("Error: input image not found: " + images.get(1)),
                ImageInputCliHandler.validationErrors(images));
    }
}
