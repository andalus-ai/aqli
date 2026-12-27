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
        executionPath = executionPath == null || executionPath.isBlank() ? "unknown" : executionPath;
        fallbackReason = fallbackReason == null || fallbackReason.isBlank() ? null : fallbackReason;
        if (fallbackApplied && fallbackReason == null) {
            throw new IllegalArgumentException("Fallback status requires a reason");
        }
        if (actualProviderReported) {
            throw new IllegalArgumentException(
                    "Actual provider reporting is not supported by the current LiteRT adapter");
        }
    }

    public static LiteRTExecutionStatus notInitialized(String requestedBackend) {
        return new LiteRTExecutionStatus(requestedBackend, "none", "not-initialized",
                false, false, null, false);
    }

    public static LiteRTExecutionStatus initialized(
            String selectedBackend, String executionPath, String fallbackReason) {
        boolean fallback = fallbackReason != null && !fallbackReason.isBlank();
        return new LiteRTExecutionStatus(
                selectedBackend, selectedBackend, executionPath, true, fallback, fallbackReason, false);
    }

    private static String normalize(String backend) {
        return backend == null || backend.isBlank() ? "unknown" : backend.trim().toUpperCase(java.util.Locale.ROOT);
    }
}
