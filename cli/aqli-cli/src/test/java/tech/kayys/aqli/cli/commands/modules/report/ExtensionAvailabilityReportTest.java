package tech.kayys.aqli.cli.commands.modules.report;

import org.junit.jupiter.api.Test;
import tech.kayys.aqli.cli.util.ExtensionAvailabilityGate;
import tech.kayys.aqli.cli.util.ExtensionAvailabilityPolicy;
import tech.kayys.aqli.plugin.core.ExtensionAvailability;
import tech.kayys.aqli.plugin.core.ExtensionAvailabilityContractReport;
import tech.kayys.aqli.plugin.core.ExtensionAvailabilityContractViolation;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExtensionAvailabilityReportTest {
    @Test
    void projectsStableAvailabilityRowsAndAggregates() {
        ExtensionAvailability healthy = availability("audio.suling", "audio", true, true);
        ExtensionAvailability unhealthy = availability("runtime.test", "runtime", false, false);

        Map<String, Object> section = ExtensionAvailabilityReport.sectionReport(
                List.of(healthy, unhealthy),
                "scoped",
                new ExtensionAvailabilityPolicy.Result(
                        false, true, "not_configured", List.of(), List.of(), List.of(), List.of()),
                ExtensionAvailabilityContractReport.fromViolations(List.of()),
                new ExtensionAvailabilityGate(true, "passed", 0, List.of()),
                false);

        assertEquals("scoped", section.get("extensionRegistryScope"));
        assertEquals(List.of("audio.suling", "runtime.test"), ExtensionAvailabilityReport.ids(List.of(healthy, unhealthy)));
        Map<?, ?> totals = (Map<?, ?>) section.get("totals");
        assertEquals(2, totals.get("extensions"));
        assertEquals(1L, totals.get("healthy"));
        assertEquals(1L, totals.get("unhealthy"));
        assertEquals(1L, totals.get("productionReady"));
        assertEquals(1L, totals.get("notProductionReady"));
        assertEquals(2, ((List<?>) section.get("extensions")).size());
        assertTrue(((Map<?, ?>) section.get("byKind")).containsKey("audio"));
    }

    @Test
    void projectsContractViolationsAndGateConfiguration() {
        ExtensionAvailabilityContractViolation violation =
                new ExtensionAvailabilityContractViolation("runtime.test", "missing_capability", "provider is incomplete");
        ExtensionAvailabilityContractReport contract =
                ExtensionAvailabilityContractReport.fromViolations(List.of(violation));
        ExtensionAvailabilityPolicy.Result policy = new ExtensionAvailabilityPolicy.Result(
                true, false, "failed", List.of("required extension runtime.test was not discovered"),
                List.of("runtime.test"), List.of(), List.of());
        ExtensionAvailabilityGate gate = new ExtensionAvailabilityGate(
                false, "policy_and_contract_failed", 2, List.of("policy: missing", "contract: invalid"));

        Map<String, Object> section = ExtensionAvailabilityReport.sectionReport(
                List.of(), "global", policy, contract, gate, true);
        Map<?, ?> contractReport = (Map<?, ?>) section.get("contract");
        Map<?, ?> gateReport = (Map<?, ?>) section.get("gate");

        assertFalse((Boolean) contractReport.get("passed"));
        assertEquals(1, contractReport.get("violationCount"));
        assertEquals("runtime.test", ((Map<?, ?>) ((List<?>) section.get("contractViolations")).getFirst())
                .get("extensionId"));
        assertTrue((Boolean) gateReport.get("failed"));
        assertTrue((Boolean) gateReport.get("failOnExtensionGate"));
    }

    @Test
    void emptyInputsProduceDeterministicEmptyTotals() {
        Map<String, Object> totals = ExtensionAvailabilityReport.totals(List.of());
        assertEquals(0, totals.get("extensions"));
        assertEquals(0L, totals.get("attached"));
        assertEquals(Map.of(), totals.get("byStatus"));
        assertEquals(Map.of(), totals.get("byKind"));
        assertTrue(ExtensionAvailabilityReport.ids(null).isEmpty());
    }

    private static ExtensionAvailability availability(String id, String kind, boolean healthy, boolean productionReady) {
        return new ExtensionAvailability(
                id, id, kind, true, false, healthy, productionReady,
                healthy ? "ready" : "unhealthy", List.of("inference"), List.of("gguf"),
                Map.of(), healthy ? "" : "provider unavailable", List.of());
    }
}
