package tech.kayys.aqli.provider.litert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LiteRTExecutionStatusTest {

    @Test
    void reportsRequestedAndSelectedBackendSeparatelyWhenFallbackOccurs() {
        LiteRTExecutionStatus status = new LiteRTExecutionStatus(
                "official_litertlm_jvm", "GPU", "CPU", true, "GPU initialization failed");

        assertEquals("OFFICIAL_LITERTLM_JVM", status.executionProvider());
        assertEquals("GPU", status.requestedBackend());
        assertEquals("CPU", status.selectedBackend());
        assertTrue(status.fallbackApplied());
        assertTrue(status.backendFallbackApplied());
        assertEquals("GPU initialization failed", status.fallbackReason());
    }

    @Test
    void doesNotReportFallbackWhenRequestedAndSelectedBackendMatch() {
        LiteRTExecutionStatus status = new LiteRTExecutionStatus(
                "OFFICIAL_LITERTLM_JVM", "CPU", "CPU", false, "");

        assertFalse(status.fallbackApplied());
        assertFalse(status.backendFallbackApplied());
    }

    @Test
    void exportsStableStructuredMetadataWithoutImplyingHardwareUtilization() {
        LiteRTExecutionStatus status = new LiteRTExecutionStatus(
                "official_litertlm_jvm", "GPU", "CPU", true, "GPU initialization failed");

        assertEquals("OFFICIAL_LITERTLM_JVM", status.asMap().get("execution_provider"));
        assertEquals("GPU", status.asMap().get("requested_backend"));
        assertEquals("CPU", status.asMap().get("selected_backend"));
        assertEquals(true, status.asMap().get("fallback_applied"));
        assertEquals(true, status.asMap().get("backend_fallback_applied"));
        assertEquals("GPU initialization failed", status.asMap().get("fallback_reason"));
    }

    @Test
    void unavailableStatusDoesNotPretendThatAProviderWasSelected() {
        LiteRTExecutionStatus status =
                LiteRTExecutionStatus.unavailable("NPU", "NPU initialization failed");

        assertEquals("UNAVAILABLE", status.executionProvider());
        assertEquals("NPU", status.requestedBackend());
        assertEquals("NONE", status.selectedBackend());
        assertFalse(status.fallbackApplied());
        assertEquals("NPU initialization failed", status.fallbackReason());
    }
}
