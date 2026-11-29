package tech.kayys.aqli.cli.commands.audio;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TtsCliOptionsValidatorGenerationOptionsTest {

    @Test
    void acceptsValidAudioGenerationOptions() {
        AudioRunOptions options = options(
                "wav", "balanced", 128, "stereo", "streaming",
                120, 30.0, 256, 64, 250.0, -3.0, -1.0, 100.0, 0.0, 100.0, 6);

        assertTrue(TtsCliOptionsValidator.validateGenerationOptions(options));
    }

    @Test
    void rejectsOutOfRangeAudioGenerationOptions() {
        AudioRunOptions options = options(
                "wav", "balanced", 7, "stereo", "streaming",
                0, 301.0, 2, 0, 10_001.0, -121.0, 1.0, -1.0, 1.0, 5_001.0, 9);

        assertFalse(TtsCliOptionsValidator.validateGenerationOptions(options));
    }

    @Test
    void rejectsUnsupportedAudioFormat() {
        assertFalse(TtsCliOptionsValidator.validateGenerationOptions(
                options("ogg", null, null, null, null,
                        null, null, null, null, null, null, null, null, null, null, null)));
    }

    private static AudioRunOptions options(
            String format,
            String quality,
            Integer bitrate,
            String channels,
            String codecDecode,
            Integer maxFrames,
            Double maxSeconds,
            Integer streamChunkKb,
            Integer streamProgressFrames,
            Double fadeMs,
            Double trimDbfs,
            Double trimPaddingMs,
            Double peakDb,
            Double gainDb,
            Double unused,
            Integer flacCompression) {
        return new AudioRunOptions(
                null, null, null, null, false,
                maxFrames, maxSeconds, format, quality, bitrate, channels, codecDecode,
                false, false, false,
                gainDb, peakDb, fadeMs, false, trimDbfs, trimPaddingMs,
                streamChunkKb, streamProgressFrames, false, false, false, false,
                flacCompression);
    }
}
