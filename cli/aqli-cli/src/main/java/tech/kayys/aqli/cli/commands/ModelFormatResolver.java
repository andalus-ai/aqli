package tech.kayys.aqli.cli.commands;

import java.nio.file.Path;
import java.util.Locale;

/**
 * Resolves format names and lightweight format hints used during CLI model routing.
 *
 * <p>This class does not inspect model contents or select an execution runner.
 * It only normalizes names and recognizes unambiguous path/reference hints.</p>
 */
final class ModelFormatResolver {

    private ModelFormatResolver() {
    }

    static String canonicalFormat(String requestedFormat) {
        if (requestedFormat == null || requestedFormat.isBlank()) {
            return null;
        }
        return switch (requestedFormat.trim().toLowerCase(Locale.ROOT)) {
            case "onnx" -> "onnx";
            case "safetensor", "safetensors", "safe-tensor", "safe-tensors" -> "safetensors";
            case "litert", "tflite", "task", "litertlm" -> "litert";
            case "gguf" -> "gguf";
            case "torchscript", "pytorch", "pt", "pth", "pts" -> "torchscript";
            default -> requestedFormat.trim().toLowerCase(Locale.ROOT);
        };
    }

    static String formatForPath(Path modelPath) {
        if (modelPath == null || modelPath.getFileName() == null) {
            return null;
        }
        String name = modelPath.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".gguf")) {
            return "gguf";
        }
        if (name.endsWith(".litertlm") || name.endsWith(".tflite") || name.endsWith(".task")) {
            return "litert";
        }
        if (name.endsWith(".onnx")) {
            return "onnx";
        }
        if (name.endsWith(".safetensors") || name.endsWith(".safetensor")) {
            return "safetensors";
        }
        if (name.endsWith(".pt") || name.endsWith(".pth") || name.endsWith(".pts")) {
            return "torchscript";
        }
        return null;
    }

    /**
     * Infers a provider from an unambiguous file extension or the historical
     * Safetensors model-store path convention.
     */
    static String providerForPathOrReference(String pathOrReference) {
        if (pathOrReference == null || pathOrReference.isBlank()) {
            return null;
        }
        String normalized = pathOrReference.replace((char) 92, '/');
        String format;
        try {
            format = formatForPath(Path.of(normalized));
        } catch (RuntimeException invalidPath) {
            format = null;
        }
        if (format == null && normalized.toLowerCase(Locale.ROOT).contains("/safetensors/")) {
            format = "safetensors";
        }
        return providerForFormat(format);
    }

    static boolean looksLikeOnnxModelReference(String requestedModel) {
        if (requestedModel == null) {
            return false;
        }
        String normalized = requestedModel.trim();
        if (normalized.regionMatches(true, 0, "hf:", 0, 3)) {
            normalized = normalized.substring(3);
        } else if (normalized.regionMatches(true, 0, "huggingface:", 0, "huggingface:".length())) {
            normalized = normalized.substring("huggingface:".length());
        }
        normalized = normalized.toLowerCase(Locale.ROOT);
        return normalized.startsWith("onnx-community/")
                || normalized.endsWith("-onnx")
                || normalized.endsWith("_onnx")
                || normalized.contains("/onnx")
                || normalized.contains("-onnx-")
                || normalized.contains("_onnx_");
    }

    static boolean shouldPreferOnnxResolution(String requestedModel, String requestedFormat, String requestedProvider) {
        if (isOnnxFormat(requestedFormat) || isOnnxProvider(requestedProvider)) {
            return true;
        }
        if ((requestedFormat != null && !requestedFormat.isBlank())
                || (requestedProvider != null && !requestedProvider.isBlank())) {
            return false;
        }
        return looksLikeOnnxModelReference(requestedModel);
    }

    static String preferredLocalIndexFormat(String requestedModel, String requestedFormat, String requestedProvider) {
        String canonicalFormat = canonicalFormat(requestedFormat);
        if (canonicalFormat != null) {
            return canonicalFormat;
        }
        if (isOnnxProvider(requestedProvider) || looksLikeOnnxModelReference(requestedModel)) {
            return "onnx";
        }
        return null;
    }

    private static boolean isOnnxFormat(String requestedFormat) {
        return "onnx".equals(canonicalFormat(requestedFormat));
    }

    static String providerForFormat(String format) {
        String canonical = canonicalFormat(format);
        if (canonical == null) {
            return null;
        }
        return switch (canonical) {
            case "gguf" -> "gguf";
            case "safetensors" -> "safetensor";
            case "litert" -> "litert";
            case "onnx" -> "onnx";
            case "torchscript" -> "libtorch";
            default -> null;
        };
    }

    static String normalizeProvider(String rawProviderId) {
        if (rawProviderId == null) {
            return null;
        }
        String trimmed = rawProviderId.trim();
        if (trimmed.isEmpty()) {
            return trimmed;
        }
        return switch (trimmed.toLowerCase(Locale.ROOT)) {
            case "torch", "torchscript", "pytorch" -> "libtorch";
            default -> trimmed.toLowerCase(Locale.ROOT);
        };
    }

    static boolean isGgufFormat(String value) {
        return value != null && value.trim().equalsIgnoreCase("gguf");
    }

    static boolean looksLikeGgufPath(String value) {
        return value != null && value.trim().toLowerCase(Locale.ROOT).endsWith(".gguf");
    }

    static boolean looksLikeLiteRtLmPath(String value) {
        return value != null && value.trim().toLowerCase(Locale.ROOT).endsWith(".litertlm");
    }

    static boolean isOnnxProvider(String value) {
        return value != null && "onnx".equalsIgnoreCase(value.trim());
    }
}
