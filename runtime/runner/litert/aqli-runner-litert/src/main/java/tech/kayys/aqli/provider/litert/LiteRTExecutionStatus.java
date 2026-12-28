package tech.kayys.aqli.provider.litert;

/**
 * Observable outcome of LiteRT runner initialization.
 *
 * <p>{@code selectedBackend} records the backend passed to the engine whose
 * initialization succeeded. It must not be interpreted as confirmation that
 * every operation executed on that hardware: LiteRT-LM does not currently
 * expose a reliable per-operation provider report through this adapter.</p>
 */
public record LiteRTExecutionStatus(
        String requestedBackend,
        String selectedBackend,
        String executionPath,
        boolean initialized,
        boolean fallbackApplied,
        String fallbackReason,
        boolean actualProviderReported) {

    public LiteRTExecutionStatus {
        requestedBackend = normalize(requestedBackend);
        selectedBackend = normalize(selectedBackend);
        executionPath = executionPath == null || executionPath.isBlank() ? "UNKNOWN"
                : executionPath.trim().toUpperCase(java.util.Locale.ROOT);
        fallbackReason = fallbackReason == null || fallbackReason.isBlank() ? null : fallbackReason;
        if (fallbackApplied && fallbackReason == null) {
            throw new IllegalArgumentException("Fallback status requires a reason");
        }
        if (actualProviderReported) {
            throw new IllegalArgumentException(
                    "Actual provider reporting is not supported by the current LiteRT adapter");
        }
    }

    public LiteRTExecutionStatus(
            String executionPath,
            String requestedBackend,
            String selectedBackend,
            boolean fallbackApplied,
            String fallbackReason) {
        this(requestedBackend, selectedBackend, executionPath, true, fallbackApplied,
                fallbackApplied && (fallbackReason == null || fallbackReason.isBlank())
                        ? "Fallback applied" : fallbackReason,
                false);
    }

    public static LiteRTExecutionStatus notInitialized(String requestedBackend) {
        return new LiteRTExecutionStatus(requestedBackend, "none", "not-initialized",
                false, false, null, false);
    }

    public String executionProvider() {
        return executionPath;
    }

    public boolean backendFallbackApplied() {
        return fallbackApplied;
    }

    public static LiteRTExecutionStatus unavailable(String requestedBackend, String reason) {
        return new LiteRTExecutionStatus(
                requestedBackend, "none", "UNAVAILABLE", false, false, reason, false);
    }

    public static LiteRTExecutionStatus initialized(
            String selectedBackend, String executionPath, String fallbackReason) {
        boolean fallback = fallbackReason != null && !fallbackReason.isBlank();
        return new LiteRTExecutionStatus(
                selectedBackend, selectedBackend, executionPath, true, fallback, fallbackReason, false);
    }

    public java.util.Map<String, Object> asMap() {
        java.util.Map<String, Object> map = new java.util.LinkedHashMap<>();
        map.put("execution_provider", executionPath);
        map.put("requested_backend", requestedBackend);
        map.put("selected_backend", selectedBackend);
        map.put("fallback_applied", fallbackApplied);
        map.put("backend_fallback_applied", fallbackApplied);
        if (fallbackReason != null) {
            map.put("fallback_reason", fallbackReason);
        }
        map.put("actual_provider_reported", actualProviderReported);
        return java.util.Collections.unmodifiableMap(map);
    }

    private static String normalize(String backend) {
        return backend == null || backend.isBlank() ? "unknown" : backend.trim().toUpperCase(java.util.Locale.ROOT);
    }
}
