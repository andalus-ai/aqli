package tech.kayys.aqli.cli.commands.runtime;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Renders the effective quantization settings shared by CLI inference commands. */
public final class QuantizationCliRenderer {

    private static final String SEPARATOR = "--------------------------------------------------";

    private QuantizationCliRenderer() {
    }

    public static void print(QuantizationRunOptions options, boolean suppressBannerDetails) {
        Objects.requireNonNull(options, "options");
        String strategy = options.strategy();
        if (suppressBannerDetails || strategy == null || strategy.isBlank()) {
            return;
        }

        String effective = effectiveStrategy(strategy);
        String kvCacheMode = options.kvCacheMode();
        String effectiveKvCacheMode = effectiveKvCacheMode(kvCacheMode);
        System.out.println("Quantization: " + strategy.toLowerCase()
                + (effective.equalsIgnoreCase(strategy) ? "" : " -> " + effective)
                + " (" + options.bits() + "-bit)");
        if (kvCacheMode != null && !kvCacheMode.equalsIgnoreCase("none")) {
            System.out.println("KV cache quantization: " + kvCacheMode.toLowerCase()
                    + (effectiveKvCacheMode.equalsIgnoreCase(kvCacheMode) ? "" : " -> " + effectiveKvCacheMode));
        } else {
            System.out.println("KV cache quantization: off");
        }
        System.out.println("--------------------------------------------------");
    }

    public static List<String> renderQuantCacheInfo(Map<String, Object> metadata, boolean suppressed) {
        if (suppressed || metadata == null || metadata.isEmpty()) {
            return List.of();
        }
        Object state = metadata.get("quant_cache_state");
        if (state == null) {
            return List.of();
        }

        StringBuilder line = new StringBuilder("Quant cache: ").append(state);
        Object path = metadata.get("quant_cache_path");
        if (path != null) {
            line.append(" (").append(path).append(")");
        }
        return List.of(line.toString(), SEPARATOR);
    }

    public static List<String> renderKvCacheQuantizationInfo(Map<String, Object> metadata) {
        if (metadata == null || metadata.isEmpty()) {
            return List.of();
        }
        Object state = metadata.get("kv_cache_quantization");
        if (state == null) {
            return List.of();
        }
        return List.of("Effective KV cache quantization: " + state, SEPARATOR);
    }

    private static String effectiveStrategy(String raw) {
        String normalized = raw == null ? "" : raw.trim().toLowerCase();
        return switch (normalized) {
            case "turbo" -> "bnb";
            case "gptq", "autoround" -> "int4";
            default -> normalized;
        };
    }

    private static String effectiveKvCacheMode(String raw) {
        String normalized = raw == null ? "" : raw.trim().toLowerCase();
        return switch (normalized) {
            case "", "none" -> "off";
            case "int8" -> "int8";
            case "int4" -> "int4";
            case "turbo" -> "int4";
            default -> normalized;
        };
    }
}
