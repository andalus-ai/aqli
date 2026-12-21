package tech.kayys.aqli.provider.litert;

/**
 * Immutable report of the LiteRT execution path selected for one model runner.
 *
 * <p>Requested and selected backends are intentionally separate: selection may
 * fall back after initialization fails. This status reports initialized runner
 * selection, not per-operation hardware utilization.</p>
 */
public record LiteRTExecutionStatus(
        String executionProvider,
        String requestedBackend,
        String selectedBackend,
        boolean fallbackApplied,
        String fallbackReason) {

    public LiteRTExecutionStatus {
        executionProvider = normalize(executionProvider, "unknown");
        requestedBackend = normalize(requestedBackend, "unknown");
        selectedBackend = normalize(selectedBackend, "unknown");
        fallbackReason = fallbackReason == null ? "" : fallbackReason;
    }

    public boolean backendFallbackApplied() {
        return fallbackApplied && !requestedBackend.equalsIgnoreCase(selectedBackend);
    }

    /** Stable, JSON-friendly fields shared by inference responses and diagnostics. */
    public java.util.Map<String, Object> asMap() {
        return java.util.Map.of(
                "execution_provider", executionProvider,
                "requested_backend", requestedBackend,
                "selected_backend", selectedBackend,
                "fallback_applied", fallbackApplied,
                "backend_fallback_applied", backendFallbackApplied(),
                "fallback_reason", fallbackReason);
    }

    private static String normalize(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim().toUpperCase(java.util.Locale.ROOT);
    }

    public static LiteRTExecutionStatus unavailable(String requestedBackend, String reason) {
        return new LiteRTExecutionStatus("UNAVAILABLE", requestedBackend, "NONE", false, reason);
    }
}
