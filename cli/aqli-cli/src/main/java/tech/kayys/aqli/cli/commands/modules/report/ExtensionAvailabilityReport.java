package tech.kayys.aqli.cli.commands.modules.report;

import tech.kayys.aqli.cli.util.ExtensionAvailabilityGate;
import tech.kayys.aqli.cli.util.ExtensionAvailabilityPolicy;
import tech.kayys.aqli.plugin.core.ExtensionAvailability;
import tech.kayys.aqli.plugin.core.ExtensionAvailabilityContractReport;
import tech.kayys.aqli.plugin.core.ExtensionAvailabilityContractViolation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * CLI-facing projections for extension availability, policy, and provider-contract reports.
 *
 * <p>Policy evaluation and provider discovery remain owned by their existing services.
 * This class only projects already-evaluated results into stable CLI report structures.
 */
public final class ExtensionAvailabilityReport {
    private ExtensionAvailabilityReport() {
    }

    public static Map<String, Object> sectionReport(
            List<ExtensionAvailability> extensions,
            String registryScope,
            ExtensionAvailabilityPolicy.Result policy,
            ExtensionAvailabilityContractReport contract,
            ExtensionAvailabilityGate gate,
            boolean failOnExtensionGate) {
        List<ExtensionAvailability> values = extensions == null ? List.of() : List.copyOf(extensions);
        Map<String, Object> byId = new LinkedHashMap<>();
        Map<String, List<Map<String, Object>>> byKind = new LinkedHashMap<>();
        List<Map<String, Object>> reports = values.stream()
                .map(ExtensionAvailabilityReport::extensionReport)
                .peek(report -> {
                    byId.put(report.get("id").toString(), report);
                    String kind = report.get("kind").toString();
                    byKind.computeIfAbsent(kind, ignored -> new ArrayList<>()).add(report);
                })
                .toList();

        Map<String, Object> section = new LinkedHashMap<>();
        section.put("extensionRegistryScope", registryScope);
        section.put("extensions", reports);
        section.put("byId", byId);
        section.put("byKind", byKind);
        section.put("totals", totals(values));
        section.put("policy", policyReport(policy));
        section.put("contract", contractReport(contract));
        section.put("contractViolations", contract == null ? List.of()
                : contract.violations().stream().map(ExtensionAvailabilityReport::contractViolationReport).toList());
        section.put("gate", gateReport(gate, failOnExtensionGate));
        return section;
    }

    public static Map<String, Object> extensionReport(ExtensionAvailability availability) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("id", availability.id());
        report.put("name", availability.name());
        report.put("kind", availability.kind());
        report.put("attached", availability.attached());
        report.put("detached", availability.detached());
        report.put("healthy", availability.healthy());
        report.put("productionReady", availability.productionReady());
        report.put("status", availability.status());
        report.put("summary", availability.compactSummary());
        report.put("capabilities", availability.capabilities());
        report.put("formats", availability.formats());
        report.put("attributes", availability.attributes());
        report.put("diagnostics", availability.diagnostics());
        report.put("remediationHints", availability.remediationHints());
        return report;
    }

    public static Map<String, Object> totals(List<ExtensionAvailability> extensions) {
        List<ExtensionAvailability> values = extensions == null ? List.of() : extensions;
        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("extensions", values.size());
        totals.put("attached", count(values, ExtensionAvailability::attached));
        totals.put("detached", count(values, ExtensionAvailability::detached));
        totals.put("healthy", count(values, ExtensionAvailability::healthy));
        totals.put("unhealthy", count(values, availability -> !availability.healthy()));
        totals.put("productionReady", count(values, ExtensionAvailability::productionReady));
        totals.put("notProductionReady", count(values, availability -> !availability.productionReady()));
        totals.put("byStatus", statusTotals(values));
        totals.put("byKind", kindTotals(values));
        return totals;
    }

    public static List<String> ids(List<ExtensionAvailability> extensions) {
        if (extensions == null || extensions.isEmpty()) {
            return List.of();
        }
        return extensions.stream()
                .map(ExtensionAvailability::id)
                .filter(id -> id != null && !id.isBlank())
                .sorted()
                .toList();
    }

    public static Map<String, Object> gateReport(ExtensionAvailabilityGate gate, boolean failOnExtensionGate) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("passed", gate.passed());
        report.put("failed", !gate.passed());
        report.put("status", gate.status());
        report.put("violationCount", gate.violationCount());
        report.put("violations", gate.violations());
        report.put("failOnExtensionGate", failOnExtensionGate);
        return report;
    }

    public static Map<String, Object> contractReport(ExtensionAvailabilityContractReport contract) {
        Map<String, Object> report = new LinkedHashMap<>();
        if (contract == null) {
            report.put("passed", true);
            report.put("failed", false);
            report.put("status", "passed");
            report.put("violationCount", 0);
            report.put("summaries", List.of());
            report.put("byExtensionId", Map.of());
            return report;
        }
        report.put("passed", contract.passed());
        report.put("failed", contract.failed());
        report.put("status", contract.status());
        report.put("violationCount", contract.violationCount());
        report.put("summaries", contract.summaries());
        report.put("byExtensionId", contract.byExtensionId().entrySet().stream()
                .collect(LinkedHashMap::new,
                        (map, entry) -> map.put(entry.getKey(), entry.getValue().stream()
                                .map(ExtensionAvailabilityReport::contractViolationReport)
                                .toList()),
                        LinkedHashMap::putAll));
        return report;
    }

    public static Map<String, Object> contractViolationReport(ExtensionAvailabilityContractViolation violation) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("extensionId", violation.extensionId());
        report.put("code", violation.code());
        report.put("message", violation.message());
        report.put("summary", violation.summary());
        return report;
    }

    public static Map<String, Object> policyReport(ExtensionAvailabilityPolicy.Result result) {
        Map<String, Object> report = new LinkedHashMap<>();
        if (result == null) {
            report.put("configured", false);
            report.put("passed", true);
            report.put("status", "not_configured");
            report.put("violations", List.of());
            report.put("requiredExtensions", List.of());
            report.put("requiredProductionExtensions", List.of());
            report.put("forbiddenExtensions", List.of());
        } else {
            report.put("configured", result.configured());
            report.put("passed", result.passed());
            report.put("status", result.status());
            report.put("violations", result.violations());
            report.put("requiredExtensions", result.requiredExtensions());
            report.put("requiredProductionExtensions", result.requiredProductionExtensions());
            report.put("forbiddenExtensions", result.forbiddenExtensions());
        }
        report.put("configuration", policyConfigurationReport());
        return report;
    }

    private static Map<String, Object> policyConfigurationReport() {
        Map<String, Object> configuration = new LinkedHashMap<>();
        configuration.put("requiredExtensions", policyConfigurationEntry(
                ExtensionAvailabilityPolicy.REQUIRED_PROPERTY, ExtensionAvailabilityPolicy.REQUIRED_ENV));
        configuration.put("requiredProductionExtensions", policyConfigurationEntry(
                ExtensionAvailabilityPolicy.REQUIRED_PRODUCTION_PROPERTY,
                ExtensionAvailabilityPolicy.REQUIRED_PRODUCTION_ENV));
        configuration.put("forbiddenExtensions", policyConfigurationEntry(
                ExtensionAvailabilityPolicy.FORBIDDEN_PROPERTY, ExtensionAvailabilityPolicy.FORBIDDEN_ENV));
        return configuration;
    }

    private static Map<String, Object> policyConfigurationEntry(String propertyName, String environmentName) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("propertyName", propertyName);
        entry.put("environmentName", environmentName);
        entry.put("source", configurationSource(propertyName, environmentName));
        return entry;
    }

    private static String configurationSource(String propertyName, String environmentName) {
        if (hasText(System.getProperty(propertyName))) {
            return "system_property";
        }
        if (hasText(System.getenv(environmentName))) {
            return "environment";
        }
        return "unset";
    }

    private static Map<String, Long> statusTotals(List<ExtensionAvailability> extensions) {
        Map<String, Long> totals = new LinkedHashMap<>();
        extensions.stream().map(ExtensionAvailability::status).sorted()
                .forEach(status -> totals.merge(status, 1L, Long::sum));
        return totals;
    }

    private static Map<String, Long> kindTotals(List<ExtensionAvailability> extensions) {
        Map<String, Long> totals = new LinkedHashMap<>();
        extensions.stream().map(ExtensionAvailability::kind).sorted()
                .forEach(kind -> totals.merge(kind, 1L, Long::sum));
        return totals;
    }

    private static long count(List<ExtensionAvailability> extensions, Predicate<ExtensionAvailability> predicate) {
        return extensions.stream().filter(predicate).count();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
