package tech.kayys.aqli.cli.commands.audio;

import java.util.Locale;
<<<<<<< HEAD
import java.util.Objects;
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
import java.util.Set;

/**
 * Validation and preset resolution logic for TTS and audio CLI options.
 */
public final class TtsCliOptionsValidator {

    public record AudioQualityPreset(String format, Integer bitrateKbps, Integer flacCompression) {
    }

    private TtsCliOptionsValidator() {
    }

<<<<<<< HEAD
    public static boolean validateAudioOptions(AudioRunOptions options) {
        Objects.requireNonNull(options, "options");
        boolean ok = true;
        if (options.format() != null && !options.format().isBlank()) {
            ok &= validateChoice(
                    "--audio-format",
                    options.format(),
                    Set.of("wav", "flac", "mp3"),
                    "wav, flac, mp3");
        }
        if (options.quality() != null && !options.quality().isBlank()) {
            ok &= validateChoice(
                    "--audio-quality",
                    options.quality(),
                    Set.of("auto", "default", "compact", "small", "speech", "balanced", "standard", "high",
                            "quality", "lossless", "archive", "flac"),
                    "compact, speech, balanced, high, lossless");
        }
        if (options.channels() != null && !options.channels().isBlank()) {
            ok &= validateChoice(
                    "--audio-channels",
                    options.channels(),
                    Set.of("auto", "1", "mono", "single", "2", "stereo", "dual-mono", "dual_mono",
                            "native", "source", "raw"),
                    "auto, mono, stereo, dual-mono, native");
        }
        if (options.codecDecode() != null && !options.codecDecode().isBlank()) {
            ok &= validateChoice(
                    "--tts-codec-decode",
                    options.codecDecode(),
                    Set.of("auto", "full", "full_decode", "decode_full", "stream", "streaming", "step",
                            "decode_step"),
                    "auto, streaming, full");
        }
        if (options.bitrateKbps() != null) {
            ok &= validateIntRange("--audio-bitrate", options.bitrateKbps(), 8, 320, "kbps");
        }
        if (options.flacCompression() != null) {
            ok &= validateIntRange("--flac-compression", options.flacCompression(), 0, 8, "");
        }
        if (options.maxFrames() != null) {
            ok &= validateIntRange("--tts-max-frames", options.maxFrames(), 1, 4096, "frames");
        }
        if (options.maxSeconds() != null) {
            ok &= validateDoubleRange("--tts-max-seconds", options.maxSeconds(), 0.01, 300.0, "seconds");
        }
        if (options.streamChunkKb() != null) {
            ok &= validateIntRange("--audio-stream-chunk-kb", options.streamChunkKb(), 4, 1024, "KiB");
        }
        if (options.streamProgressFrames() != null) {
            ok &= validateIntRange("--tts-stream-progress-frames", options.streamProgressFrames(), 1, 4096, "frames");
        }
        if (options.fadeMs() != null) {
            ok &= validateDoubleRange("--audio-fade-ms", options.fadeMs(), 0.0, 10_000.0, "ms");
        }
        if (options.trimDbfs() != null) {
            ok &= validateDoubleRange("--audio-trim-db", options.trimDbfs(), -120.0, -0.1, "dBFS");
        }
        if (options.trimPaddingMs() != null) {
            ok &= validateDoubleRange("--audio-trim-padding-ms", options.trimPaddingMs(), 0.0, 5_000.0, "ms");
        }
        if (options.peakDb() != null) {
            ok &= validateDoubleRange("--audio-peak-db", options.peakDb(), -60.0, 0.0, "dBFS");
        }
        if (options.gainDb() != null) {
            ok &= validateDoubleRange("--audio-gain-db", options.gainDb(), -60.0, 60.0, "dB");
        }
        return ok;
    }

=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    public static boolean validateChoice(String option, String value, Set<String> allowed, String displayAllowed) {
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (allowed.contains(normalized)) {
            return true;
        }
        System.err.println("Error: invalid " + option + " value: " + value);
        System.err.println("Supported values: " + displayAllowed);
        return false;
    }

    public static boolean validateIntRange(String option, int value, int min, int max, String unit) {
        if (value >= min && value <= max) {
            return true;
        }
        String suffix = unit == null || unit.isBlank() ? "" : " " + unit;
        System.err.println("Error: " + option + " must be between " + min + " and " + max + suffix
                + " (got " + value + ").");
        return false;
    }

    public static boolean validateDoubleRange(String option, double value, double min, double max, String unit) {
        if (Double.isFinite(value) && value >= min && value <= max) {
            return true;
        }
        String suffix = unit == null || unit.isBlank() ? "" : " " + unit;
        System.err.println("Error: " + option + " must be between "
                + formatRangeNumber(min) + " and " + formatRangeNumber(max) + suffix
                + " (got " + value + ").");
        return false;
    }

    public static String formatRangeNumber(double value) {
        if (Math.rint(value) == value) {
            return String.format(Locale.ROOT, "%.0f", value);
        }
        return String.format(Locale.ROOT, "%.2f", value);
    }

<<<<<<< HEAD
=======
    /**
     * Validates the user-supplied TTS and audio-generation settings before
     * model resolution or inference begins.
     */
    public static boolean validateGenerationOptions(AudioRunOptions options) {
        java.util.Objects.requireNonNull(options, "audio options");
        boolean ok = true;
        if (options.format() != null && !options.format().isBlank()) {
            ok &= validateChoice("--audio-format", options.format(),
                    Set.of("wav", "flac", "mp3"), "wav, flac, mp3");
        }
        if (options.quality() != null && !options.quality().isBlank()) {
            ok &= validateChoice("--audio-quality", options.quality(),
                    Set.of("auto", "default", "compact", "small", "speech", "balanced", "standard", "high",
                            "quality", "lossless", "archive", "flac"),
                    "compact, speech, balanced, high, lossless");
        }
        if (options.channels() != null && !options.channels().isBlank()) {
            ok &= validateChoice("--audio-channels", options.channels(),
                    Set.of("auto", "1", "mono", "single", "2", "stereo", "dual-mono", "dual_mono",
                            "native", "source", "raw"),
                    "auto, mono, stereo, dual-mono, native");
        }
        if (options.codecDecode() != null && !options.codecDecode().isBlank()) {
            ok &= validateChoice("--tts-codec-decode", options.codecDecode(),
                    Set.of("auto", "full", "full_decode", "decode_full", "stream", "streaming", "step",
                            "decode_step"),
                    "auto, streaming, full");
        }
        if (options.bitrateKbps() != null) {
            ok &= validateIntRange("--audio-bitrate", options.bitrateKbps(), 8, 320, "kbps");
        }
        if (options.flacCompression() != null) {
            ok &= validateIntRange("--flac-compression", options.flacCompression(), 0, 8, "");
        }
        if (options.maxFrames() != null) {
            ok &= validateIntRange("--tts-max-frames", options.maxFrames(), 1, 4096, "frames");
        }
        if (options.maxSeconds() != null) {
            ok &= validateDoubleRange("--tts-max-seconds", options.maxSeconds(), 0.01, 300.0, "seconds");
        }
        if (options.streamChunkKb() != null) {
            ok &= validateIntRange("--audio-stream-chunk-kb", options.streamChunkKb(), 4, 1024, "KiB");
        }
        if (options.streamProgressFrames() != null) {
            ok &= validateIntRange("--tts-stream-progress-frames", options.streamProgressFrames(), 1, 4096, "frames");
        }
        if (options.fadeMs() != null) {
            ok &= validateDoubleRange("--audio-fade-ms", options.fadeMs(), 0.0, 10_000.0, "ms");
        }
        if (options.trimDbfs() != null) {
            ok &= validateDoubleRange("--audio-trim-db", options.trimDbfs(), -120.0, -0.1, "dBFS");
        }
        if (options.trimPaddingMs() != null) {
            ok &= validateDoubleRange("--audio-trim-padding-ms", options.trimPaddingMs(), 0.0, 5_000.0, "ms");
        }
        if (options.peakDb() != null) {
            ok &= validateDoubleRange("--audio-peak-db", options.peakDb(), -60.0, 0.0, "dBFS");
        }
        if (options.gainDb() != null) {
            ok &= validateDoubleRange("--audio-gain-db", options.gainDb(), -60.0, 60.0, "dB");
        }
        return ok;
    }

>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    public static AudioQualityPreset audioQualityPreset(String audioQuality) {
        if (audioQuality == null || audioQuality.isBlank()) {
            return null;
        }
        return switch (audioQuality.trim().toLowerCase(Locale.ROOT)) {
            case "auto", "default" -> null;
            case "compact", "small" -> new AudioQualityPreset("mp3", 64, null);
            case "speech" -> new AudioQualityPreset("mp3", 96, null);
            case "balanced", "standard" -> new AudioQualityPreset("mp3", 128, null);
            case "high", "quality" -> new AudioQualityPreset("mp3", 192, null);
            case "lossless", "archive", "flac" -> new AudioQualityPreset("flac", null, 8);
            default -> null;
        };
    }

    public static String effectiveAudioFormat(String audioFormat, AudioQualityPreset preset) {
        if (audioFormat != null && !audioFormat.isBlank()) {
            return audioFormat.trim().toLowerCase(Locale.ROOT);
        }
        return preset == null ? null : preset.format();
    }

    public static Integer effectiveAudioBitrateKbps(Integer audioBitrateKbps, AudioQualityPreset preset, String effectiveAudioFormat) {
        if (audioBitrateKbps != null) {
            return audioBitrateKbps;
        }
        if (preset == null || preset.bitrateKbps() == null) {
            return null;
        }
        return "mp3".equalsIgnoreCase(effectiveAudioFormat) ? preset.bitrateKbps() : null;
    }

    public static Integer effectiveFlacCompression(Integer flacCompression, AudioQualityPreset preset, String effectiveAudioFormat) {
        if (flacCompression != null) {
            return flacCompression;
        }
        if (preset == null || preset.flacCompression() == null) {
            return null;
        }
        return "flac".equalsIgnoreCase(effectiveAudioFormat) ? preset.flacCompression() : null;
    }
}
