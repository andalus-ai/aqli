package tech.kayys.aqli.cli.commands.extensions;

import tech.kayys.aqli.cli.util.RouteBenchmarkCacheReportContract;
import tech.kayys.aqli.sdk.route.*;
import tech.kayys.aqli.safetensor.engine.route.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import tech.kayys.aqli.cli.util.ExtensionAvailabilityGate;
import tech.kayys.aqli.cli.util.ExtensionAvailabilityPolicy;
import tech.kayys.aqli.cli.util.ExternalPluginClasspath;
import tech.kayys.aqli.cli.util.ExternalPluginClasspathScope;
import tech.kayys.aqli.cli.util.ModelFamilyBundleGate;
import tech.kayys.aqli.cli.util.ModelFamilyBundleManifest;
import tech.kayys.aqli.cli.util.ModelFamilyContractViolationReports;
import tech.kayys.aqli.cli.util.ModelFamilyResolutionReportContract;
import tech.kayys.aqli.cli.util.PluginAvailabilityChecker;
import tech.kayys.aqli.cli.util.PluginDirectoryReadinessReports;
import tech.kayys.aqli.cli.util.PluginGateViolationReports;
import tech.kayys.aqli.cli.util.PluginGates;
import tech.kayys.aqli.cli.util.RouteBenchmarkCacheReportContract;
import tech.kayys.aqli.sdk.route.RoutePreflightDiagnosticContract;
import tech.kayys.aqli.sdk.route.RouteReportPayloadContract;
import tech.kayys.aqli.sdk.route.RunnerRouteReportContract;
import tech.kayys.aqli.cli.util.SulingAudioExtensionAvailabilityProvider;
import tech.kayys.aqli.cli.util.UnifiedRuntimeRequirementCompatibility;
import tech.kayys.aqli.cli.util.UnifiedRuntimeRequirementRecommendations;
import tech.kayys.aqli.cli.util.UnifiedRuntimeRequirementReportFields;
import tech.kayys.aqli.cli.util.UnifiedRuntimeRequirementReports;
import tech.kayys.aqli.cli.util.UnifiedRuntimeRequirementResolver;
import tech.kayys.aqli.plugin.core.ExtensionAvailability;
import tech.kayys.aqli.plugin.core.ExtensionAvailabilityContractReport;
import tech.kayys.aqli.plugin.core.ExtensionAvailabilityContractViolation;
import tech.kayys.aqli.plugin.core.ExtensionAvailabilityRegistry;
import tech.kayys.aqli.plugin.kernel.KernelPlatform;
import tech.kayys.aqli.plugin.kernel.KernelPlatformDetector;
import tech.kayys.aqli.plugin.runner.RunnerPlugin;
import tech.kayys.aqli.plugin.runner.RunnerPluginManager;
import tech.kayys.aqli.sdk.core.AqliSdk;
import tech.kayys.aljabr.spi.model.ModelFamilyCapabilityMatrixEntry;
import tech.kayys.aljabr.spi.model.ModelFamilyContractViolation;
import tech.kayys.aljabr.spi.model.ModelFamilyPlugin;
import tech.kayys.aljabr.spi.model.ModelFamilyPluginRegistry;
import tech.kayys.aljabr.spi.model.ModelFamilyRuntimeCompatibility;
import tech.kayys.aljabr.spi.model.ModelFamilyRuntimeCompatibilitySummary;
import tech.kayys.aljabr.spi.model.ModelFamilyRuntimeManifest;
import tech.kayys.aljabr.spi.model.ModelFamilyUnifiedRuntimeRequirement;
import tech.kayys.aljabr.spi.model.ModelFamilySupportReport;
import tech.kayys.aqli.spi.multimodal.UnifiedRuntimeManifest;
import tech.kayys.aqli.spi.multimodal.UnifiedRuntimeManifestViolation;
import tech.kayys.aqli.spi.multimodal.UnifiedRuntimeRegistry;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import static tech.kayys.aqli.cli.commands.extensions.ExtensionsModels.*;

/**
 * Renders human-readable terminal tables, diagnostics, and JSON output for ExtensionsCommand.
 */
public final class ExtensionsConsolePrinter {

    private final ExtensionsContext ctx;
    private final ExtensionsInspectionSupport inspection;
    private final ExtensionsJsonReportBuilder reports;

    public ExtensionsConsolePrinter(
            ExtensionsContext ctx,
            ExtensionsInspectionSupport inspection,
            ExtensionsJsonReportBuilder reports) {
        this.ctx = ctx;
        this.inspection = inspection;
        this.reports = reports;
    }

    public void printJsonReport(ExternalPluginClasspathScope pluginScope) {
        printJson(reports.buildJsonReport(pluginScope), "modules JSON report");
    }

    public void printJson(Map<String, Object> report, String reportName) {
        try {
            System.out.println(JSON.writeValueAsString(report));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to render " + reportName, e);
        }
    }

    public void printKernelInfo() {
        System.out.println(BOLD + "=== Kernel Platform ===" + RESET);
        KernelPlatform platform = KernelPlatformDetector.detect();
        System.out.printf("  Platform:     %s%s%s%n", CYAN, platform.getDisplayName(), RESET);
        System.out.printf("  GPU Accel:    %s%n", platform.isCpu()
                ? YELLOW + "No (CPU only)" + RESET
                : GREEN + "Yes" + RESET);
        System.out.printf("  Architecture: %s%n", System.getProperty("os.arch", "unknown"));
        System.out.printf("  OS:           %s %s%n",
                System.getProperty("os.name", "unknown"),
                System.getProperty("os.version", ""));
        System.out.printf("  Java:         %s (%s)%n",
                System.getProperty("java.version", "unknown"),
                System.getProperty("java.vendor", "unknown"));
    }

    public void printExtensions() {
        Set<String> runtimeProviders = inspection.getRuntimeProviderIds();

        System.out.println(BOLD + "=== Runtime Modules ===" + RESET);
        System.out.printf("  %-8s %-12s %-18s %-10s %-10s%n",
                "TYPE", "NAME", "PROFILE", "PACKAGED", "PROVIDER");
        System.out.println("  " + "-".repeat(62));

        int shown = 0;
        for (ExtensionDef ext : EXTENSIONS) {
            boolean packaged = inspection.isClassPresent(ext.markerClass());
            boolean providerAvailable = runtimeProviders.contains(ext.providerId());
            if (!ctx.showAll() && !packaged) {
                continue;
            }
            String packagedStr = packaged ? GREEN + "yes" + RESET : DIM + "no" + RESET;
            String providerStr = providerAvailable ? GREEN + "yes" + RESET : DIM + "no" + RESET;
            System.out.printf("  %-8s %-12s %-18s %-19s %-19s%n",
                    ext.type(),
                    ext.name(),
                    ext.profile(),
                    packagedStr,
                    providerStr);
            shown++;
        }

        if (shown == 0) {
            System.out.println("  No packaged runtime modules found. Use --all to see all possible modules.");
        }

        if (!runtimeProviders.isEmpty()) {
            System.out.printf("%n  " + DIM + "Active providers: %s" + RESET + "%n",
                    String.join(", ", runtimeProviders));
        }
    }

    public void printRunnerPlugins() {
        System.out.println(BOLD + "=== Runner Plugins ===" + RESET);
        try {
            Map<String, RunnerPlugin> plugins = inspection.collectRunnerPlugins();
            if (plugins.isEmpty()) {
                System.out.println("  No runner plugins discovered.");
                return;
            }

            System.out.printf("  %-20s %-12s %-10s%n", "ID", "FORMAT", "STATUS");
            System.out.println("  " + "-".repeat(44));

            int count = 0;
            for (RunnerPlugin plugin : plugins.values()) {
                String id = plugin.id();
                String format = plugin.format() != null ? plugin.format() : "unknown";
                String status = GREEN + "active" + RESET;
                System.out.printf("  %-20s %-12s %-19s%n", id, format, status);
                count++;
            }

            if (count == 0) {
                System.out.println("  No runner plugins active.");
            } else {
                System.out.printf("%n  " + DIM + "Total runners: %d" + RESET + "%n", count);
            }
            Map<String, Object> benchmarkCache = RouteBenchmarkCacheReports.summaryReport(0);
            System.out.printf("  " + DIM + "Route benchmark cache: %s, entries=%s, file=%s" + RESET + "%n",
                    Boolean.TRUE.equals(benchmarkCache.get("enabled")) ? "enabled" : "disabled",
                    benchmarkCache.get("entryCount"),
                    benchmarkCache.get("cacheFile"));
        } catch (Exception e) {
            System.out.println("  " + YELLOW + "Failed to enumerate runner plugins: " + e.getMessage() + RESET);
        }
    }


    public void printModelFamilies(ExternalPluginClasspathScope pluginScope) {
        System.out.println(BOLD + "=== Model Family Plugins ===" + RESET);
        try {
            ModelFamilyPluginRegistry registry = inspection.collectModelFamilyPluginRegistry(pluginScope.discoveryClassLoader());
            Map<String, ModelFamilyPlugin> families = inspection.collectModelFamilyPlugins(registry);
            ModelFamilyBundleManifest manifest = ModelFamilyBundleManifest.load();
            printPluginClasspathScope(pluginScope);
            printModelFamilyBundleManifest(manifest, families, registry);
            if (families.isEmpty()) {
                if (manifest.detached()) {
                    System.out.println("  Model-family plugins intentionally detached by this CLI build.");
                    System.out.println(
                            "  Rebuild with -Paqli.modelFamilies=core,direct,vlm,embedding,research,all or another selector alias to attach them.");
                    System.out.println(
                            "  Or attach external plugin jars/classes with --plugin-dir, --plugin-classpath, or AQLI_PLUGIN_DIRS.");
                } else {
                    System.out.println("  No model-family plugins discovered.");
                }
                return;
            }

            System.out.printf("  %-14s %-18s %-13s %-16s %-18s %-14s %-24s%n",
                    "ID", "NAME", "PROFILE", "CAPABILITIES", "TOKENIZER", "DIRECT", "REASON");
            System.out.println("  " + "-".repeat(126));

            for (ModelFamilyPlugin plugin : families.values()) {
                var report = plugin.supportReport();
                String direct = report.directSafetensorReady()
                        ? GREEN + report.directSafetensorStatus().name().toLowerCase(Locale.ROOT) + RESET
                        : DIM + report.directSafetensorStatus().name().toLowerCase(Locale.ROOT) + RESET;
                String capabilities = report.capabilities().stream()
                        .limit(3)
                        .map(Enum::name)
                        .map(String::toLowerCase)
                        .reduce((a, b) -> a + "," + b)
                        .orElse("none");
                String tokenizers = report.tokenizerKinds().stream()
                        .limit(2)
                        .map(kind -> kind.name().toLowerCase())
                        .reduce((a, b) -> a + "," + b)
                        .orElse(DIM + "none" + RESET);
                System.out.printf("  %-14s %-18s %-13s %-16s %-27s %-23s %-24s%n",
                        report.id(),
                        report.displayName(),
                        report.bundleProfile().key(),
                        capabilities,
                        tokenizers,
                        direct,
                        inspection.shortText(report.directSafetensorReason(), 24));
            }

            List<ModelFamilyCapabilityMatrixEntry> matrix = registry.capabilityMatrix();
            printModelFamilyCapabilitySummary(matrix);
            printModelFamilyTokenizerCoverageSummary(families);

            List<String> directCaveats = families.values().stream()
                    .map(ModelFamilyPlugin::supportReport)
                    .filter(report -> !report.directSafetensorCaveats().isEmpty())
                    .map(report -> "  - " + report.id() + ": " + report.shortDirectSafetensorSummary())
                    .toList();
            if (!directCaveats.isEmpty()) {
                System.out.println();
                System.out.println("  " + YELLOW + "Partial direct SafeTensor caveats:" + RESET);
                directCaveats.forEach(System.out::println);
            }

            var conflicts = registry.modelTypeConflicts();
            if (!conflicts.isEmpty()) {
                System.out.println();
                System.out.println("  " + YELLOW + "Model family claim conflicts:" + RESET);
                for (var conflict : conflicts) {
                    System.out.println("  - " + conflict.claimType() + " '" + conflict.claim() + "' claimed by "
                            + conflict.familyIds());
                }
            }

            var contractViolations = registry.contractViolations();
            if (!contractViolations.isEmpty()) {
                System.out.println();
                System.out.println("  " + YELLOW + "Model family contract violations:" + RESET);
                System.out.println("  " + CYAN + "Model family contract categories:" + RESET + " "
                        + modelFamilyContractCategorySummary(contractViolations));
                for (var violation : contractViolations) {
                    System.out.println("  - ["
                            + ModelFamilyContractViolationReports.category(violation)
                            + "] "
                            + violation.summary());
                }
                System.out.println("  " + CYAN + "Model family contract recommendations:" + RESET);
                ModelFamilyContractViolationReports.remediationHints(contractViolations)
                        .forEach(hint -> System.out.println("    - " + hint));
            }

            System.out.printf("%n  " + DIM + "Total model families: %d" + RESET + "%n", families.size());
        } catch (Exception e) {
            System.out.println("  " + YELLOW + "Failed to enumerate model families: " + e.getMessage() + RESET);
        }
    }

    public void printUnifiedRuntimes(ExternalPluginClasspathScope pluginScope) {
        System.out.println(BOLD + "=== Unified Multimodal Runtimes ===" + RESET);
        try {
            UnifiedRuntimeRegistry registry = inspection.collectUnifiedRuntimeRegistry(pluginScope.discoveryClassLoader());
            ModelFamilyPluginRegistry modelFamilyRegistry = inspection.collectModelFamilyPluginRegistry(
                    pluginScope.discoveryClassLoader());
            ModelFamilyBundleManifest bundleManifest = ModelFamilyBundleManifest.load();
            List<UnifiedRuntimeRequirementCompatibility> requirements = UnifiedRuntimeRequirementResolver.evaluate(
                    modelFamilyRegistry,
                    registry,
                    bundleManifest.families());
            printPluginClasspathScope(pluginScope);
            if (registry.reports().isEmpty()) {
                System.out.println("  No unified multimodal runtimes discovered.");
                System.out.println(
                        "  Attach runtime jars/classes with --plugin-dir, --plugin-classpath, or AQLI_PLUGIN_DIRS.");
                printUnifiedRuntimeRequirements(requirements);
                return;
            }

            System.out.printf("  %-28s %-14s %-28s %-20s %-8s%n",
                    "RUNTIME", "READINESS", "MODEL_TYPES", "MODALITIES", "VALID");
            System.out.println("  " + "-".repeat(108));
            for (UnifiedRuntimeRegistry.UnifiedRuntimeReport runtime : registry.reports()) {
                UnifiedRuntimeManifest manifest = runtime.manifest();
                String readiness = manifest == null ? "unavailable" : manifest.readiness().statusLabel();
                String modelTypes = manifest == null
                        ? "-"
                        : inspection.joinedLimited(manifest.modelTypes(), 3);
                String modalities = manifest == null
                        ? "-"
                        : inspection.joinedLimited(manifest.inputModalities().stream()
                                .map(modality -> modality.name().toLowerCase(Locale.ROOT))
                                .toList(), 4);
                String valid = runtime.valid() ? GREEN + "yes" + RESET : YELLOW + "no" + RESET;
                System.out.printf("  %-28s %-14s %-28s %-20s %-17s%n",
                        runtime.runtimeId(),
                        readiness,
                        modelTypes,
                        modalities,
                        valid);
            }

            var conflicts = registry.modelTypeConflicts();
            if (!conflicts.isEmpty()) {
                System.out.println();
                System.out.println("  " + YELLOW + "Unified runtime claim conflicts:" + RESET);
                for (var conflict : conflicts) {
                    System.out.println("  - " + conflict.summary());
                }
            }

            List<UnifiedRuntimeManifestViolation> violations = registry.reports().stream()
                    .flatMap(report -> report.violations().stream())
                    .toList();
            if (!violations.isEmpty()) {
                System.out.println();
                System.out.println("  " + YELLOW + "Unified runtime manifest violations:" + RESET);
                for (UnifiedRuntimeManifestViolation violation : violations) {
                    System.out.println("  - " + violation.summary());
                }
            }

            printUnifiedRuntimeRequirements(requirements);

            System.out.printf("%n  " + DIM + "Total unified runtimes: %d" + RESET + "%n",
                    registry.reports().size());
        } catch (Exception e) {
            System.out.println("  " + YELLOW + "Failed to enumerate unified runtimes: " + e.getMessage() + RESET);
        }
    }

    public void printUnifiedRuntimeRequirements(
            List<UnifiedRuntimeRequirementCompatibility> requirements) {
        System.out.println();
        Map<String, Object> section = UnifiedRuntimeRequirementReports.modelFamilyRequirementSection(requirements);
        if (requirements == null || requirements.isEmpty()) {
            System.out.println("  Selected model-family requirements: none");
            printUnifiedRuntimeRequirementContract(section);
            return;
        }

        long compatibleCount = requirements.stream()
                .filter(UnifiedRuntimeRequirementCompatibility::compatible)
                .count();
        long attentionCount = requirements.stream()
                .filter(UnifiedRuntimeRequirementCompatibility::requiresAttention)
                .count();
        System.out.printf("  Selected model-family requirements: %s (selected=%d, ready=%d, attention=%d)%n",
                attentionCount == 0 ? GREEN + "ready" + RESET : YELLOW + "attention" + RESET,
                requirements.size(),
                compatibleCount,
                attentionCount);
        printUnifiedRuntimeRequirementContract(section);
        Map<String, Object> totals = unifiedRuntimeRequirementTotals(section, requirements);
        Map<String, Long> problemCodeCounts = unifiedRuntimeRequirementProblemCodeCounts(totals);
        if (!problemCodeCounts.isEmpty()) {
            System.out.println("  Attention problem codes: " + inspection.problemCodeSummary(problemCodeCounts));
        }
        printUnifiedRuntimeRequirementIssues(totals);
        printUnifiedRuntimeRequirementRecommendations(totals);
        System.out.printf("  %-24s %-26s %-20s %-24s %-24s%n",
                "FAMILY", "MODEL_TYPE", "STATUS", "REQUIRED", "RUNTIMES");
        System.out.println("  " + "-".repeat(122));
        for (UnifiedRuntimeRequirementCompatibility requirement : requirements) {
            System.out.printf("  %-24s %-26s %-20s %-24s %-24s%n",
                    inspection.shortText(requirement.familyId(), 24),
                    inspection.shortText(requirement.modelType(), 26),
                    colorUnifiedRequirementStatus(requirement),
                    inspection.joinedLimited(requirement.requiredInputModalities(), 4),
                    inspection.joinedLimited(requirement.runtimeIds(), 3));
            if (requirement.requiresAttention() && !requirement.effectiveRemediationHints().isEmpty()) {
                System.out.println("    Hint: " + requirement.effectiveRemediationHints().getFirst());
            }
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> unifiedRuntimeRequirementTotals(
            Map<String, Object> section,
            List<UnifiedRuntimeRequirementCompatibility> requirements) {
        Object totals = section.get(UnifiedRuntimeRequirementReportFields.Section.MODEL_FAMILY_REQUIREMENT_TOTALS);
        if (totals instanceof Map<?, ?>) {
            return (Map<String, Object>) totals;
        }
        return UnifiedRuntimeRequirementReports.totals(requirements);
    }

    public void printUnifiedRuntimeRequirementContract(Map<String, Object> section) {
        Object value = section.get(
                UnifiedRuntimeRequirementReportFields.Section.MODEL_FAMILY_REQUIREMENT_CONTRACT);
        if (!(value instanceof Map<?, ?> contract)) {
            return;
        }
        boolean passed = Boolean.TRUE.equals(contract.get(UnifiedRuntimeRequirementReportFields.Contract.PASSED));
        String status = passed ? GREEN + "ready" + RESET : YELLOW + "attention" + RESET;
        String schemaVersion = inspection.issueText(
                contract,
                UnifiedRuntimeRequirementReportFields.Contract.SCHEMA_VERSION,
                "unknown");
        String problemCount = inspection.issueText(
                contract,
                UnifiedRuntimeRequirementReportFields.Contract.PROBLEM_COUNT,
                "0");
        String fingerprint = inspection.shortText(inspection.issueText(
                contract,
                UnifiedRuntimeRequirementReportFields.Contract.SCHEMA_FINGERPRINT,
                "unknown"), 22);
        System.out.printf("  Requirement report contract: %s (schema=%s, problems=%s, fingerprint=%s)%n",
                status,
                schemaVersion,
                problemCount,
                fingerprint);
        List<String> problems = inspection.issueStringList(contract, UnifiedRuntimeRequirementReportFields.Contract.PROBLEMS);
        for (String problem : problems) {
            System.out.println("    Contract problem: " + problem);
        }
    }

    public Map<String, Long> unifiedRuntimeRequirementProblemCodeCounts(
            Map<String, Object> totals) {
        Object counts = totals.get(UnifiedRuntimeRequirementReportFields.Totals.PROBLEM_CODE_COUNTS);
        if (!(counts instanceof Map<?, ?> rawCounts)) {
            return Map.of();
        }
        Map<String, Long> normalized = new TreeMap<>();
        for (Map.Entry<?, ?> entry : rawCounts.entrySet()) {
            if (entry.getKey() instanceof String key && entry.getValue() instanceof Number count) {
                normalized.put(key, count.longValue());
            }
        }
        return new LinkedHashMap<>(normalized);
    }

    public void printUnifiedRuntimeRequirementIssues(Map<String, Object> totals) {
        Object issues = totals.get(UnifiedRuntimeRequirementReportFields.Totals.ISSUES);
        if (!(issues instanceof List<?> issueReports) || issueReports.isEmpty()) {
            return;
        }
        System.out.println("  Attention issues:");
        for (Object issueReport : issueReports) {
            if (!(issueReport instanceof Map<?, ?> issue)) {
                continue;
            }
            String problemCode = inspection.issueText(
                    issue,
                    UnifiedRuntimeRequirementReportFields.Issue.PROBLEM_CODE,
                    "unknown");
            String status = inspection.issueText(issue, UnifiedRuntimeRequirementReportFields.Issue.STATUS, problemCode);
            String count = inspection.issueText(issue, UnifiedRuntimeRequirementReportFields.Issue.COUNT, "0");
            String familyIds = inspection.joinedLimited(
                    inspection.issueStringList(issue, UnifiedRuntimeRequirementReportFields.Issue.FAMILY_IDS),
                    4);
            String modelTypes = inspection.joinedLimited(
                    inspection.issueStringList(issue, UnifiedRuntimeRequirementReportFields.Issue.MODEL_TYPES),
                    4);
            System.out.println("    - " + problemCode + " (" + count + ", status=" + status
                    + ", families=" + familyIds + ", model_types=" + modelTypes + ")");
            Object hints = issue.get(UnifiedRuntimeRequirementReportFields.Issue.REMEDIATION_HINTS);
            if (hints instanceof List<?> hintReports && !hintReports.isEmpty()) {
                System.out.println("      Hint: " + hintReports.getFirst());
            }
        }
    }

    public void printUnifiedRuntimeRequirementRecommendations(Map<String, Object> totals) {
        List<String> recommendations = UnifiedRuntimeRequirementRecommendations.fromTotals(totals);
        if (recommendations.isEmpty()) {
            return;
        }
        System.out.println("  Attention recommendations:");
        for (String recommendation : recommendations) {
            System.out.println("    - " + recommendation);
        }
    }


    public void printModelFamilyCapabilitySummary(List<ModelFamilyCapabilityMatrixEntry> matrix) {
        if (matrix.isEmpty()) {
            return;
        }

        System.out.println();
        System.out.println("  " + CYAN + "Capability matrix summary:" + RESET);
        System.out.printf(
                "  families=%d causal_lm=%d tokenizer=%d adapters-present=%d direct-ready=%d multimodal=%d moe=%d system_prompt=%d%n",
                matrix.size(),
                reports.count(matrix, ModelFamilyCapabilityMatrixEntry::causalLm),
                reports.count(matrix, ModelFamilyCapabilityMatrixEntry::tokenizer),
                reports.count(matrix, ModelFamilyCapabilityMatrixEntry::architectureAdapterPresent),
                reports.count(matrix, ModelFamilyCapabilityMatrixEntry::directSafetensorReady),
                reports.count(matrix, ModelFamilyCapabilityMatrixEntry::multimodal),
                reports.count(matrix, ModelFamilyCapabilityMatrixEntry::moe),
                reports.count(matrix, ModelFamilyCapabilityMatrixEntry::systemPrompt));
    }

    public void printModelFamilyTokenizerCoverageSummary(Map<String, ModelFamilyPlugin> families) {
        if (families.isEmpty()) {
            return;
        }
        Map<String, Object> coverage = reports.modelFamilyTokenizerCoverageReport(families);
        @SuppressWarnings("unchecked")
        Map<String, Integer> kindCounts = (Map<String, Integer>) coverage.get("tokenizerKindCounts");
        @SuppressWarnings("unchecked")
        List<String> missingFamilyIds = (List<String>) coverage.get("missingFamilyIds");
        String kindSummary = kindCounts.isEmpty()
                ? "-"
                : kindCounts.entrySet().stream()
                        .map(entry -> entry.getKey() + "=" + entry.getValue())
                        .reduce((left, right) -> left + ", " + right)
                        .orElse("-");

        System.out.println();
        System.out.println("  " + CYAN + "Tokenizer metadata coverage:" + RESET);
        System.out.printf(
                "  ready=%d pending=%d missing=%d undiscovered=%d kinds=%s%n",
                coverage.get("tokenizerMetadataReadyCount"),
                coverage.get("tokenizerMetadataPendingCount"),
                coverage.get("tokenizerMetadataMissingCount"),
                coverage.get("undiscoveredFamilyCount"),
                kindSummary);
        if (!missingFamilyIds.isEmpty()) {
            System.out.printf("  %sMissing tokenizer metadata:%s %s%n",
                    YELLOW, RESET, String.join(", ", missingFamilyIds));
        }
    }

    public void printModelFamilyBundleManifest(
            ModelFamilyBundleManifest manifest,
            Map<String, ModelFamilyPlugin> discoveredFamilies,
            ModelFamilyPluginRegistry registry) {
        if (!manifest.present()) {
            return;
        }

        System.out.printf("  Build selectors: %s%n", manifest.joinedSelectors());
        System.out.printf("  Build selector source: %s%n", manifest.displaySelectorSource());
        System.out.printf("  Build bundle policy: %s%n", manifest.displayBundlePolicyStatus());
        System.out.printf("  Build policy source: %s%n", manifest.displayPolicySource());
        System.out.printf("  Build fixture status: %s%n", manifest.displayFixtureStatus());
        System.out.printf("  Build availability: %s%n",
                PluginAvailabilityChecker.modelFamilyBundleAvailability(
                        manifest,
                        discoveredFamilies.keySet()).compactSummary());
        ModelFamilyBundleGate gate = PluginAvailabilityChecker.modelFamilyBundleGate(
                manifest,
                discoveredFamilies.keySet(),
                registry);
        System.out.printf("  Build gate: %s%s%s (%d violation(s))%n",
                gate.passed() ? GREEN : YELLOW,
                gate.status(),
                RESET,
                gate.violationCount());
        if (gate.failed()) {
            gate.violations().forEach(violation -> System.out.println("    - " + violation));
        }
        printModelFamilyBundleRuntimeCompatibility(manifest, registry);
        System.out.printf("  Build preset:   %s%n", manifest.displayBundlePreset());
        System.out.printf("  Build preset policy: %s%n", manifest.displayBundlePresetPolicyStatus());
        System.out.printf("  Build production safety: %s%n", manifest.displayProductionSafetyStatus());
        System.out.printf("  Build preset conformance: %s%n", manifest.displayActiveBundlePresetConformance());
        System.out.printf("  Build fingerprint: %s%n", manifest.displayFingerprint());
        System.out.printf("  Build profiles:  %s%n", manifest.displayProfiles());
        System.out.printf("  Build families:  %s%n", manifest.displayFamilies());
        if (!manifest.tokenizerMetadataPendingFamilies().isEmpty()) {
            System.out.printf("  Build tokenizer pending: %s%n",
                    manifest.tokenizerMetadataPendingFamilies().stream()
                            .map(familyId -> {
                                String reason = manifest.tokenizerMetadataPendingReasons().get(familyId);
                                return reason == null || reason.isBlank()
                                        ? familyId
                                        : familyId + " (" + reason + ")";
                            })
                            .reduce((left, right) -> left + ", " + right)
                            .orElse("-"));
        }

        List<String> missing = manifest.missingDiscovered(discoveredFamilies.keySet());
        if (!missing.isEmpty()) {
            System.out.printf("  %sManifest mismatch:%s expected families not discovered: %s%n",
                    YELLOW, RESET, String.join(", ", missing));
        }
        List<String> countProblems = manifest.countConsistencyProblems();
        if (!countProblems.isEmpty()) {
            System.out.printf("  %sManifest count mismatch:%s %s%n",
                    YELLOW, RESET, String.join("; ", countProblems));
        }

        if (ctx.showAll()) {
            System.out.printf("  Requested selector families: %s%n", manifest.joinedRequestedFamilies());
            System.out.printf("  Requested selector profiles: %s%n", manifest.joinedRequestedProfiles());
            System.out.printf("  Requested selector aliases: %s%n", manifest.joinedRequestedAliases());
            System.out.printf("  Available build selectors: %s%n", manifest.joinedAvailableSelectors());
            System.out.printf("  Available bundle presets: %s%n", manifest.joinedAvailableBundlePresets());
            System.out.printf("  Build bundle presets: %s%n", manifest.joinedBundlePresets());
            System.out.printf("  Build selector aliases: %s%n", manifest.joinedBundleAliases());
            System.out.printf("  Complete selector aliases: %s%n", manifest.joinedCompleteBundleAliases());
            System.out.printf("  Partial selector aliases: %s%n", manifest.joinedPartialBundleAliases());
            System.out.printf("  Unbundled families: %s%n", manifest.joinedOmittedFamiliesWithProfiles());
        }
        System.out.println();
    }

    public void printModelFamilyBundleRuntimeCompatibility(
            ModelFamilyBundleManifest manifest,
            ModelFamilyPluginRegistry registry) {
        ModelFamilyRuntimeCompatibilitySummary summary = registry
                .directSafetensorCompatibilitySummaryForFamilies(manifest.families());
        String requirement = manifest.requiresDirectSafetensorRuntime() ? "required" : "optional";
        List<String> blockedFamilyIds = manifest.families().stream()
                .filter(id -> !summary.compatibleFamilyIds().contains(id))
                .toList();
        String status = summary.empty()
                ? DIM + "none" + RESET
                : blockedFamilyIds.isEmpty() ? GREEN + "ready" + RESET : YELLOW + "blocked" + RESET;
        System.out.printf(
                "  Build direct runtime: %s (%s, selected=%d, compatible=%d, blocked=%d)%n",
                status,
                requirement,
                summary.familyCount(),
                summary.compatibleFamilyIds().size(),
                blockedFamilyIds.size());
        if (!blockedFamilyIds.isEmpty()) {
            System.out.printf("    Blocked families: %s%n", String.join(", ", blockedFamilyIds));
        }
        if (!summary.problemCounts().isEmpty()) {
            System.out.printf("    Runtime problems: %s%n", inspection.shortProblemCounts(summary.problemCounts()));
        }
    }


    public void printPluginClasspathScope(ExternalPluginClasspathScope pluginScope) {
        if (pluginScope.discoveryClassLoader() == null) {
            printPluginDirectoryScope();
            return;
        }
        System.out.printf("  Registry scope: %s%n", pluginScope.registryScope());
        System.out.printf("  External plugin classpath: %s%n",
                String.join(", ", pluginScope.displayClasspath()));
        printPluginDirectoryScope();
    }

    public void printPluginDirectoryScope() {
        printPluginDirectoryScope(false);
    }

    public void printPluginDirectoryScope(boolean alwaysPrint) {
        ExternalPluginClasspath.PluginDirectoryReport directories = ExternalPluginClasspath
                .pluginDirectoryReport(ctx.externalPluginDirectories());
        if (directories.activeDirectories().isEmpty() && !directories.defaultDirectoryExists() && !alwaysPrint) {
            return;
        }

        if (alwaysPrint) {
            System.out.printf("  Plugin dirs active: %s%n", inspection.displayPathsOrNone(directories.activeDirectories()));
            System.out.printf("  Plugin dir sources: command=%d configured=%d defaultAutoload=%s%n",
                    directories.commandDirectories().size(),
                    directories.configuredDirectories().size(),
                    directories.defaultDirectoryAutoloadEnabled() ? "on" : "off");
        }
        if (!directories.commandDirectories().isEmpty()) {
            System.out.printf("  Plugin dirs: %s%n",
                    String.join(", ", ExternalPluginClasspath.display(directories.commandDirectories())));
        }
        if (!directories.configuredDirectories().isEmpty()) {
            System.out.printf("  Configured plugin dirs: %s%n",
                    String.join(", ", ExternalPluginClasspath.display(directories.configuredDirectories())));
        }
        if (directories.defaultDirectoryExists() && !directories.defaultDirectoryActive()) {
            System.out.printf("  Default plugin dir: %s %s%n",
                    directories.defaultDirectory(),
                    DIM + "(exists; pass --plugin-dir or set AQLI_PLUGIN_AUTOLOAD_DEFAULT_DIR=true to load)" + RESET);
        } else if (directories.defaultDirectoryActive()) {
            System.out.printf("  Default plugin dir: %s %s%n",
                    directories.defaultDirectory(),
                    GREEN + "(active)" + RESET);
        } else if (alwaysPrint) {
            System.out.printf("  Default plugin dir: %s %s%n",
                    directories.defaultDirectory(),
                    DIM + "(missing; autoload "
                            + (directories.defaultDirectoryAutoloadEnabled() ? "on" : "off") + ")" + RESET);
        }
    }

    public void printPluginDoctor(ExternalPluginClasspathScope pluginScope) {
        PluginDoctorSnapshot snapshot = inspection.pluginDoctorSnapshot(pluginScope);
        Map<String, Object> extensionTotals = reports.extensionAvailabilityTotals(snapshot.extensions());
        ModelFamilyRuntimeCompatibilitySummary directSummary = snapshot.directSafetensorSummary();

        System.out.println(BOLD + "=== Plugin Doctor ===" + RESET);
        System.out.printf("  Scope: %s%n", pluginScope.registryScope());
        if (pluginScope.active()) {
            System.out.printf("  External plugin classpath: %s%n",
                    String.join(", ", pluginScope.displayClasspath()));
        } else {
            System.out.println("  External plugin classpath: none (using packaged/global registry)");
        }
        printPluginDirectoryScope(true);
        printPluginDirectoryReadiness(snapshot.pluginDirectoryInspection());
        printRouteBenchmarkCacheReadiness(snapshot.routeBenchmarkCache());
        System.out.printf("  Overall: %s (%d violation(s))%n",
                coloredGateStatus(snapshot.pluginGates().passed(), snapshot.pluginGates().status()),
                snapshot.pluginGates().violationCount());
        System.out.printf("  Gate categories: %s%n", pluginGateCategorySummary(snapshot.pluginGates()));
        System.out.printf("  Extension gate: %s (%d violation(s))%n",
                coloredGateStatus(snapshot.extensionGate().passed(), snapshot.extensionGate().status()),
                snapshot.extensionGate().violationCount());
        System.out.printf("  Model-family gate: %s (%d violation(s))%n",
                coloredGateStatus(snapshot.modelFamilyGate().passed(), snapshot.modelFamilyGate().status()),
                snapshot.modelFamilyGate().violationCount());

        System.out.println();
        System.out.printf("  Extensions: discovered=%s attached=%s healthy=%s productionReady=%s%n",
                extensionTotals.get("extensions"),
                extensionTotals.get("attached"),
                extensionTotals.get("healthy"),
                extensionTotals.get("productionReady"));
        System.out.printf("  Extension ids: %s%n", inspection.joinedLimited(inspection.extensionIds(snapshot.extensions()), 12));
        System.out.printf("  Unified runtimes: discovered=%d productionReady=%s conflicts=%d%n",
                snapshot.unifiedRuntimeRegistry().reports().size(),
                snapshot.unifiedRuntimeRegistry().reports().stream()
                        .filter(report -> report.manifestAvailable()
                                && report.manifest().productionReady()
                                && report.valid())
                        .count(),
                snapshot.unifiedRuntimeRegistry().modelTypeConflicts().size());
        printUnifiedRuntimeRequirements(snapshot.unifiedRuntimeRequirementCompatibility());

        System.out.printf("  Model families: discovered=%d selected=%d selectedDiscovered=%d%n",
                snapshot.modelFamilies().size(),
                snapshot.manifest().families().size(),
                inspection.selectedDiscoveredFamilyCount(snapshot));
        System.out.printf("  Model family ids: %s%n",
                inspection.joinedLimited(snapshot.modelFamilies().keySet().stream().sorted().toList(), 12));
        System.out.printf("  Bundle preset: %s%n", snapshot.manifest().displayBundlePreset());
        System.out.printf("  Bundle availability: %s%n", snapshot.bundleAvailability().compactSummary());
        System.out.printf("  Bundle production safety: %s%n", snapshot.manifest().displayProductionSafetyStatus());

        List<String> blockedFamilyIds = snapshot.manifest().families().stream()
                .filter(id -> !directSummary.compatibleFamilyIds().contains(id))
                .toList();
        String directStatus = directSummary.empty()
                ? DIM + "none" + RESET
                : blockedFamilyIds.isEmpty() ? GREEN + "ready" + RESET : YELLOW + "blocked" + RESET;
        System.out.printf(
                "  Direct SafeTensor: %s (selected=%d compatible=%d blocked=%d)%n",
                directStatus,
                directSummary.familyCount(),
                directSummary.compatibleFamilyIds().size(),
                blockedFamilyIds.size());

        List<String> missingFamilies = snapshot.manifest().missingDiscovered(snapshot.modelFamilies().keySet());
        if (!missingFamilies.isEmpty()) {
            System.out.printf("  %sMissing selected families:%s %s%n",
                    YELLOW, RESET, String.join(", ", missingFamilies));
        }
        if (!blockedFamilyIds.isEmpty()) {
            System.out.printf("  %sDirect runtime blocked families:%s %s%n",
                    YELLOW, RESET, String.join(", ", blockedFamilyIds));
        }
        if (snapshot.pluginGates().failed()) {
            System.out.println();
            System.out.println("  " + YELLOW + "Gate violations:" + RESET);
            snapshot.pluginGates().violations().forEach(violation -> System.out.println("    - " + violation));
        }

        System.out.println();
        System.out.println(BOLD + "Recommendations" + RESET);
        inspection.pluginDoctorRecommendations(pluginScope, snapshot)
                .forEach(recommendation -> System.out.println("  - " + recommendation));
    }

    public void printPluginDirectoryReadiness(
            ExternalPluginClasspath.PluginDirectoryInspection inspection) {
        if (inspection.activeDirectories().isEmpty() && inspection.jars().isEmpty() && inspection.errors().isEmpty()) {
            return;
        }
        System.out.printf(
                "  Plugin jar readiness: jars=%d model-family=%d ready=%d not-ready=%d "
                        + "unified-runtime=%d ready=%d not-ready=%d "
                        + "tokenizer-metadata=%d ready/%d pending/%d missing/%d invalid%n",
                inspection.jarCount(),
                inspection.modelFamilyPluginCandidates(),
                inspection.pluginInstallReady(),
                inspection.pluginInstallNotReady(),
                inspection.unifiedRuntimePluginCandidates(),
                inspection.unifiedRuntimeReady(),
                inspection.unifiedRuntimeNotReady(),
                inspection.pluginTokenizerMetadataReady(),
                inspection.pluginTokenizerMetadataPending(),
                inspection.pluginTokenizerMetadataMissing(),
                inspection.pluginTokenizerMetadataInvalid());
        for (String error : inspection.errors()) {
            System.out.println("    - " + error);
        }
        inspection.jars().stream()
                .filter(ExternalPluginClasspath.PluginDirectoryJarReport::pluginInstallCandidate)
                .forEach(jar -> System.out.printf("    - %s (%s): %s%n",
                        jar.path(),
                        jar.pluginInstallReady() ? "ready" : "not-ready",
                        pluginDirectoryJarReadinessDetail(jar)));
        inspection.jars().stream()
                .filter(ExternalPluginClasspath.PluginDirectoryJarReport::hasUnifiedMultimodalRuntimeServiceEntry)
                .forEach(jar -> System.out.printf("    - %s (unified-runtime): providers=%s%n",
                        jar.path(),
                        jar.unifiedRuntimeReady()
                                ? String.join(",", jar.unifiedMultimodalRuntimeProviders())
                                : "not-ready: " + String.join("; ", jar.unifiedRuntimeErrors())));
    }

    public static String pluginDirectoryJarReadinessDetail(
            ExternalPluginClasspath.PluginDirectoryJarReport jar) {
        if (jar.pluginInstallReady()) {
            return "mainClass=" + (jar.pluginMainClass().isBlank() ? "unknown" : jar.pluginMainClass())
                    + "; pluginId=" + (jar.pluginDescriptorId().isBlank() ? "unknown" : jar.pluginDescriptorId())
                    + "; families=" + (jar.pluginFamilies().isEmpty()
                            ? "none"
                            : String.join(",", jar.pluginFamilies()))
                    + "; tokenizerKind=" + (jar.pluginTokenizerKind().isBlank()
                            ? "unspecified"
                            : jar.pluginTokenizerKind())
                    + "; tokenizerKinds=" + (jar.pluginTokenizerKinds().isEmpty()
                            ? "none"
                            : String.join(",", jar.pluginTokenizerKinds()))
                    + "; tokenizerMetadataStatus=" + jar.pluginTokenizerMetadataStatus()
                    + (jar.pluginTokenizerMetadataPendingReason().isBlank()
                            ? ""
                            : "; tokenizerMetadataPendingReason=" + jar.pluginTokenizerMetadataPendingReason());
        }
        return String.join("; ", jar.pluginInstallErrors());
    }


    public void printRouteBenchmarkCacheReadiness(Map<String, Object> report) {
        if (report == null || report.isEmpty()) {
            return;
        }
        System.out.printf(
                "  Route benchmark cache: %s (strictHealthy=%s trusted=%s fresh=%s stale=%s)%n",
                report.getOrDefault("profileTrustStatus", "unknown"),
                report.getOrDefault("strictHealthy", false),
                report.getOrDefault("trustedEntryCount", 0),
                report.getOrDefault("freshEntryCount", 0),
                report.getOrDefault("staleEntryCount", 0));
        List<String> problems = inspection.stringList(report.get("problems"));
        if (!problems.isEmpty()) {
            System.out.printf("  %sRoute benchmark cache problems:%s %s%n",
                    YELLOW, RESET, String.join(", ", problems));
        }
    }


    public void printExtensionAvailability(ExternalPluginClasspathScope pluginScope) {
        ExtensionAvailabilityRegistry registry = inspection.extensionAvailabilityRegistry(pluginScope.discoveryClassLoader());
        List<ExtensionAvailability> extensions = registry.availabilityReports();

        System.out.println(BOLD + "=== Extension Availability ===" + RESET);
        printPluginClasspathScope(pluginScope);
        if (extensions.isEmpty()) {
            System.out.println("  No extension availability providers discovered.");
            return;
        }

        Map<String, Object> totals = reports.extensionAvailabilityTotals(extensions);
        System.out.printf("  Summary: extensions=%s attached=%s detached=%s healthy=%s productionReady=%s%n",
                totals.get("extensions"),
                totals.get("attached"),
                totals.get("detached"),
                totals.get("healthy"),
                totals.get("productionReady"));
        ExtensionAvailabilityPolicy.Result policy = ExtensionAvailabilityPolicy.fromRuntimeConfiguration()
                .evaluate(extensions);
        if (policy.configured()) {
            System.out.printf("  Policy: %s%s%s (%d violation(s))%n",
                    policy.passed() ? GREEN : YELLOW,
                    policy.status(),
                    RESET,
                    policy.violations().size());
            policy.violations().forEach(violation -> System.out.println("    - " + violation));
        }
        ExtensionAvailabilityContractReport contract = registry.contractReport();
        System.out.printf("  Contract: %s%s%s (%d violation(s))%n",
                contract.passed() ? GREEN : YELLOW,
                contract.status(),
                RESET,
                contract.violationCount());
        if (contract.failed()) {
            System.out.println("  " + YELLOW + "Contract violations:" + RESET);
            contract.summaries().forEach(summary -> System.out.println("    - " + summary));
        }
        ExtensionAvailabilityGate gate = ExtensionAvailabilityGate.evaluate(policy, contract);
        System.out.printf("  Release gate: %s%s%s (%d violation(s))%n",
                gate.passed() ? GREEN : YELLOW,
                gate.status(),
                RESET,
                gate.violationCount());

        System.out.printf("  %-14s %-10s %-18s %-14s %-12s %-20s%n",
                "ID", "KIND", "NAME", "STATUS", "PRODUCTION", "FORMATS");
        System.out.println("  " + "-".repeat(94));
        for (ExtensionAvailability availability : extensions) {
            System.out.printf("  %-14s %-10s %-18s %-23s %-21s %-20s%n",
                    availability.id(),
                    availability.kind(),
                    availability.name(),
                    colorStatus(availability.status()),
                    availability.productionReady() ? GREEN + "ready" + RESET : YELLOW + "not-ready" + RESET,
                    availability.formats().isEmpty() ? DIM + "none" + RESET
                            : String.join(", ", availability.formats()));
            if (!availability.remediationHints().isEmpty()) {
                System.out.println("    Hint: " + availability.remediationHints().getFirst());
            }
        }
    }

    public void printPluginGates(ExternalPluginClasspathScope pluginScope) {
        PluginGates gates = inspection.currentPluginGates(pluginScope);

        System.out.println(BOLD + "=== Plugin Gates ===" + RESET);
        System.out.printf("  Combined gate: %s%s%s (%d violation(s))%n",
                gates.passed() ? GREEN : YELLOW,
                gates.status(),
                RESET,
                gates.violationCount());
        System.out.printf("  Extension gate: %s (%d violation(s))%n",
                gates.extensionStatus(),
                gates.extensionViolationCount());
        System.out.printf("  Model-family gate: %s (%d violation(s))%n",
                gates.modelFamilyStatus(),
                gates.modelFamilyViolationCount());
        System.out.printf("  Gate categories: %s%n", pluginGateCategorySummary(gates));
        if (gates.failed()) {
            gates.violations().forEach(violation -> System.out.println("    - " + violation));
        }
    }


    public void printDynamicPlugins() {
        System.out.println(BOLD + "=== Dynamic Plugins ===" + RESET);
        try {
            List<tech.kayys.aqli.spi.plugin.AqliPlugin.PluginMetadata> plugins = ctx.sdk().listPlugins();
            if (plugins != null && !plugins.isEmpty()) {
                for (var plugin : plugins) {
                    System.out.printf("  - %s (%s) v%s%n",
                            plugin.implementationClass(), plugin.id(), plugin.version());
                }
            } else {
                System.out.println("  No dynamic plugins discovered.");
            }
        } catch (Exception e) {
            System.out.println("  " + YELLOW + "Failed to fetch plugins: " + e.getMessage() + RESET);
        }

        System.out.println();
        System.out.println(DIM + "Tip: enable cloud modules at build time with "
                + "-Pext-cloud-gemini,ext-cloud-cerebras" + RESET);
        System.out.println(DIM + "Tip: select model-family bundles with "
                + "-Paqli.modelFamilies=direct,vlm,embedding,moe,research, none or all" + RESET);
    }


    public String coloredGateStatus(boolean passed, String status) {
        return (passed ? GREEN : YELLOW) + status + RESET;
    }

    public String pluginGateCategorySummary(PluginGates gates) {
        List<String> activeCategories = PluginGateViolationReports.categories(gates).entrySet().stream()
                .filter(entry -> entry.getValue() > 0)
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .toList();
        return activeCategories.isEmpty() ? "none" : String.join(", ", activeCategories);
    }

    public String modelFamilyContractCategorySummary(List<ModelFamilyContractViolation> violations) {
        List<String> activeCategories = ModelFamilyContractViolationReports.categories(violations).entrySet().stream()
                .filter(entry -> entry.getValue() > 0)
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .toList();
        return activeCategories.isEmpty() ? "none" : String.join(", ", activeCategories);
    }

    public String colorUnifiedRequirementStatus(UnifiedRuntimeRequirementCompatibility requirement) {
        if (requirement != null && requirement.compatible()) {
            return GREEN + requirement.status() + RESET;
        }
        String status = requirement == null ? "unknown" : requirement.status();
        return YELLOW + status + RESET;
    }

    public String colorStatus(String status) {
        if ("ready".equalsIgnoreCase(status)) {
            return GREEN + status + RESET;
        }
        if ("fallback".equalsIgnoreCase(status) || "detached".equalsIgnoreCase(status)) {
            return YELLOW + status + RESET;
        }
        return DIM + status + RESET;
    }
}
