package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.OptionalInt;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import tech.kayys.aqli.cli.commands.image.ImageMetadataRunOptions;
import tech.kayys.aqli.cli.commands.media.MediaMetadataRunOptions;

class RunMediaSidecarCliHandlerTest {

    @TempDir
    Path tempDir;

    @Test
    void returnsEmptyWhenNoStandaloneSidecarOperationWasRequested() {
        OptionalInt result = RunMediaSidecarCliHandler.runRequestedOperation(
                new MediaMetadataRunOptions(null, false, null, null),
                new ImageMetadataRunOptions(null, false, null, null),
                null);

        assertFalse(result.isPresent());
    }

    @Test
    void audioRefreshHasPriorityAndMissingSidecarReturnsFailure() {
        Path sidecar = tempDir.resolve("missing-audio.json");
        OptionalInt result = RunMediaSidecarCliHandler.runRequestedOperation(
                new MediaMetadataRunOptions(null, false, sidecar.toString(), sidecar.toString()),
                new ImageMetadataRunOptions(null, false, "missing-image.json", "missing-image.json"),
                null);

        assertTrue(result.isPresent());
        assertEquals(1, result.getAsInt());
    }
}
