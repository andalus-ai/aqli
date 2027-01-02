package tech.kayys.aqli.cli.metrics;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Standardized, backend-neutral snapshot of inference metrics and diagnostics
 * for CLI TUI status bars, verbose tables, and JSON output.
 */
public record CliMetricsSnapshot(
        String provider,
        String backend,
        Integer promptTokens,
        int outputTokens,
        Double loadMs,
        Double prefillMs,
        Double decodeMs,
        Double ttftMs,
        double durationMs) {

    public CliMetricsSnapshot {
        outputTokens = Math.max(0, outputTokens);
        if (promptTokens != null && promptTokens < 0) {
            promptTokens = 0;
        }
        if (!Double.isFinite(durationMs) || durationMs < 0.0) {
            durationMs = 0.0;
        }
    }

    /** Total prompt + output tokens when prompt token count is available. */
    public Integer totalTokens() {
        return promptTokens == null ? null : promptTokens + outputTokens;
    }

    /** End-to-end output tokens per second based on {@link #durationMs}. */
    public double tokensPerSecond() {
        return durationMs > 0.0 && outputTokens > 0 ? outputTokens * 1000.0 / durationMs : 0.0;
    }

    /** Prefill throughput in prompt tokens per second, or {@code null} if unavailable. */
    public Double prefillTokensPerSecond() {
        if (promptTokens == null || prefillMs == null || !Double.isFinite(prefillMs) || prefillMs <= 0.0) {
            return null;
        }
        return promptTokens * 1000.0 / prefillMs;
    }

    /** Decode throughput in output tokens per second, or {@code null} if unavailable. */
    public Double decodeTokensPerSecond() {
        if (decodeMs == null || !Double.isFinite(decodeMs) || decodeMs <= 0.0 || outputTokens <= 0) {
            return null;
        }
        return outputTokens * 1000.0 / decodeMs;
    }

    /** Time per output token (TPOT) in milliseconds, or {@code null} if unavailable. */
    public Double tpotMs() {
        if (outputTokens <= 0) {
            return null;
        }
        Double basisMs = decodeMs != null && decodeMs > 0.0 ? decodeMs : (durationMs > 0.0 ? durationMs : null);
        return basisMs == null ? null : basisMs / outputTokens;
    }

    /** Compact single-line summary suitable for interactive TUI status lines. */
    public String toCompactSummary() {
        List<String> parts = new ArrayList<>();
        if (promptTokens != null) {
            parts.add(promptTokens + " in / " + outputTokens + " out");
        } else {
            parts.add(outputTokens + " out");
        }
        parts.add(String.format(Locale.ROOT, "%.2fs", durationMs / 1000.0));
        double tps = tokensPerSecond();
        if (tps > 0.0) {
            parts.add(String.format(Locale.ROOT, "%.2f t/s", tps));
        }
        if (ttftMs != null && Double.isFinite(ttftMs) && ttftMs >= 0.0) {
            parts.add(String.format(Locale.ROOT, "TTFT %.1f ms", ttftMs));
        }
        Double tpot = tpotMs();
        if (tpot != null) {
            parts.add(String.format(Locale.ROOT, "TPOT %.1f ms/tok", tpot));
        }
        if (backend != null && !backend.isBlank()) {
            parts.add("backend=" + backend);
        } else if (provider != null && !provider.isBlank()) {
            parts.add("provider=" + provider);
        }
        return String.join(" | ", parts);
    }

    /** Aligned multi-line diagnostic table for verbose CLI and benchmark output. */
    public String toDiagnosticTable() {
        StringBuilder sb = new StringBuilder();
        sb.append("Performance Metrics:\n");
        if (provider != null && !provider.isBlank()) {
            sb.append(String.format("  %-16s = %s%n", "provider", provider));
        }
        if (backend != null && !backend.isBlank()) {
            sb.append(String.format("  %-16s = %s%n", "backend", backend));
        }
        if (promptTokens != null) {
            sb.append(String.format("  %-16s = %d%n", "prompt tokens", promptTokens));
        }
        sb.append(String.format("  %-16s = %d%n", "output tokens", outputTokens));
        if (loadMs != null) {
            sb.append(String.format(Locale.ROOT, "  %-16s = %9.2f ms%n", "load time", loadMs));
        }
        if (ttftMs != null) {
            sb.append(String.format(Locale.ROOT, "  %-16s = %9.2f ms%n", "TTFT", ttftMs));
        }
        if (prefillMs != null) {
            Double prefillTps = prefillTokensPerSecond();
            sb.append(prefillTps != null
                    ? String.format(Locale.ROOT, "  %-16s = %9.2f ms (%.2f t/s)%n", "prefill", prefillMs, prefillTps)
                    : String.format(Locale.ROOT, "  %-16s = %9.2f ms%n", "prefill", prefillMs));
        }
        if (decodeMs != null) {
            Double decodeTps = decodeTokensPerSecond();
            sb.append(decodeTps != null
                    ? String.format(Locale.ROOT, "  %-16s = %9.2f ms (%.2f t/s)%n", "decode", decodeMs, decodeTps)
                    : String.format(Locale.ROOT, "  %-16s = %9.2f ms%n", "decode", decodeMs));
        }
        sb.append(String.format(Locale.ROOT, "  %-16s = %9.2f ms (%.2f t/s)%n", "total duration", durationMs, tokensPerSecond()));
        Double tpot = tpotMs();
        if (tpot != null) {
            sb.append(String.format(Locale.ROOT, "  %-16s = %9.2f ms/tok%n", "TPOT", tpot));
        }
        return sb.toString();
    }

    /** Structured JSON-ready map matching OpenTelemetry/CI diagnostic fields. */
    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        if (provider != null) map.put("provider", provider);
        if (backend != null) map.put("backend", backend);
        if (promptTokens != null) map.put("promptTokens", promptTokens);
        map.put("outputTokens", outputTokens);
        Integer total = totalTokens();
        if (total != null) map.put("totalTokens", total);
        if (loadMs != null) map.put("loadMs", loadMs);
        if (prefillMs != null) map.put("prefillMs", prefillMs);
        Double prefillTps = prefillTokensPerSecond();
        if (prefillTps != null) map.put("prefillTokensPerSecond", prefillTps);
        if (decodeMs != null) map.put("decodeMs", decodeMs);
        Double decodeTps = decodeTokensPerSecond();
        if (decodeTps != null) map.put("decodeTokensPerSecond", decodeTps);
        if (ttftMs != null) map.put("ttftMs", ttftMs);
        Double tpot = tpotMs();
        if (tpot != null) map.put("tpotMs", tpot);
        map.put("durationMs", durationMs);
        map.put("tokensPerSecond", tokensPerSecond());
        return map;
    }
}
