package tech.kayys.aqli.provider.litert;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Immutable, transport-neutral report of a LiteRT runner initialization outcome.
 *
 * <p>The selected backend describes the backend selected during initialization.
 * It is not proof of per-operation accelerator utilization. The LiteRT APIs used
 * by this adapter do not consistently expose authoritative provider information.</p>
 */
public record LiteRTExecutionStatus(
        String executionProvider,
        String requestedBackend,
        String selectedBackend,
        boolean initialized,
        String fallbackReason) {

    public LiteRTExecutionStatus {
        executionProvider = normalizeIdentifier(executionProvider, "UNKNOWN");
        requestedBackend = normalizeIdentifier(requestedBackend, "UNKNOWN");
        selectedBackend = normalizeIdentifier(selectedBackend, "NONE");
        fallbackReason = normalizeReason(fallbackReason);
        if (!initialized && !"NONE".equals(selectedBackend)) {
            throw new IllegalArgumentException(
                    "An uninitialized runner cannot report a selected backend");
        }
    }

    /** True when initialization succeeded through a documented fallback path. */
    public boolean fallbackApplied() {
        return initialized && fallbackReason != null;
    }

    /** True when a successful fallback selected a different backend. */
    public boolean backendFallbackApplied() {
        return fallbackApplied() && !requestedBackend.equals(selectedBackend);
    }

    /**
     * The current adapter cannot prove which hardware provider executed every
     * operation. Keep this explicit rather than inferring it from selection.
     */
    public boolean actualProviderReported() {
        return false;
    }

    /** Stable metadata representation shared by responses, diagnostics and plugins. */
    public Map<String, Object> asMap() {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("execution_provider", executionProvider);
        metadata.put("requested_backend", requestedBackend);
        metadata.put("selected_backend", selectedBackend);
        metadata.put("initialized", initialized);
        metadata.put("fallback_applied", fallbackApplied());
        metadata.put("backend_fallback_applied", backendFallbackApplied());
        if (fallbackReason != null) {
            metadata.put("fallback_reason", fallbackReason);
        }
        metadata.put("actual_provider_reported", actualProviderReported());
        return Map.copyOf(metadata);
    }

    public static LiteRTExecutionStatus unavailable(String requestedBackend, String reason) {
        return new LiteRTExecutionStatus(
                "UNAVAILABLE", requestedBackend, "NONE", false, reason);
    }

    public static LiteRTExecutionStatus notInitialized(String requestedBackend) {
        return unavailable(requestedBackend, "Runner has not initialized");
    }

    public static LiteRTExecutionStatus initialized(
            String selectedBackend, String executionPath, String fallbackReason) {
        return new LiteRTExecutionStatus(
                executionPath, selectedBackend, selectedBackend, true, fallbackReason);
    }

    private static String normalizeIdentifier(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
    }

    private static String normalizeReason(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
