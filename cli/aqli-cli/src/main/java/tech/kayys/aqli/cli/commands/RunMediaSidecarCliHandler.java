package tech.kayys.aqli.cli.commands;

import java.util.OptionalInt;

import tech.kayys.aqli.cli.commands.image.ImageMetadataRunOptions;
import tech.kayys.aqli.cli.commands.media.MediaMetadataRunOptions;

/** Dispatches standalone media sidecar verify/refresh operations. */
final class RunMediaSidecarCliHandler {

    private RunMediaSidecarCliHandler() {
    }

    static OptionalInt runRequestedOperation(
            MediaMetadataRunOptions mediaOptions,
            ImageMetadataRunOptions imageOptions,
            String outputPath) {
        if (mediaOptions != null
                && mediaOptions.audioRefreshPath() != null
                && !mediaOptions.audioRefreshPath().isBlank()) {
            return OptionalInt.of(
                    MediaMetadataSidecarCliHandler.refreshAudioMetadataSidecar(
                            mediaOptions.audioRefreshPath(), outputPath)
                            ? 0 : 1);
        }
        if (mediaOptions != null
                && mediaOptions.audioVerifyPath() != null
                && !mediaOptions.audioVerifyPath().isBlank()) {
            return OptionalInt.of(
                    MediaMetadataSidecarCliHandler.verifyAudioMetadataSidecar(
                            mediaOptions.audioVerifyPath(), outputPath)
                            ? 0 : 1);
        }
        if (imageOptions != null
                && imageOptions.imageRefreshPath() != null
                && !imageOptions.imageRefreshPath().isBlank()) {
            return OptionalInt.of(
                    MediaMetadataSidecarCliHandler.refreshImageMetadataSidecar(
                            imageOptions.imageRefreshPath(), outputPath)
                            ? 0 : 1);
        }
        if (imageOptions != null
                && imageOptions.imageVerifyPath() != null
                && !imageOptions.imageVerifyPath().isBlank()) {
            return OptionalInt.of(
                    MediaMetadataSidecarCliHandler.verifyImageMetadataSidecar(
                            imageOptions.imageVerifyPath(), outputPath)
                            ? 0 : 1);
        }
        return OptionalInt.empty();
    }
}
