package tech.kayys.aqli.cli.commands.extensions;

import tech.kayys.aqli.cli.commands.ExtensionsCommand;
import tech.kayys.aqli.cli.commands.RunnerRouteContractBundle;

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
 * Builds structured JSON reports for aqli modules --json and --doctor --json.
 */
public final class ExtensionsJsonReportBuilder {

    private final ExtensionsContext ctx;
    private final ExtensionsInspectionSupport inspection;

    public ExtensionsJsonReportBuilder(ExtensionsContext ctx, ExtensionsInspectionSupport inspection) {
        this.ctx = ctx;
        this.inspection = inspection;
    }

    public Map<String, Object> buildJsonReport(ExternalPluginClasspathScope pluginScope) {
        ModelFamilyPluginRegistry modelFamilyRegistry = inspection.collectModelFamilyPluginRegistry(
                pluginScope.discoveryClassLoader());
        Map<String, ModelFamilyPlugin> families = inspection.collectModelFamilyPlugins(modelFamilyRegistry);
        ExtensionAvailabilityRegistry extensionRegistry = inspection.extensionAvailabilityRegistry(
                pluginScope.discoveryClassLoader());
        UnifiedRuntimeRegistry unifiedRuntimeRegistry = inspection.collectUnifiedRuntimeRegistry(
                pluginScope.discoveryClassLoader());
        ModelFamilyBundleManifest manifest = ModelFamilyBundleManifest.load();

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("schemaVersion", JSON_SCHEMA_VERSION);
        report.put("showAll", ctx.showAll());
        report.put("externalPluginClasspath", pluginScope.displayClasspath());
        report.put("pluginDirectories", pluginDirectoryReport());
        report.put("kernel", kernelReport());
        report.put("runtimeModules", runtimeModuleReports());
        report.put("runnerPlugins", runnerPluginSectionReport());
        Map<String, Object> extensionAvailability = extensionAvailabilitySectionReport(extensionRegistry,
                pluginScope.registryScope());
        Map<String, Object> modelFamilyBundle = modelFamilyBundleReport(
                manifest,
                families,
                modelFamilyRegistry,
                pluginScope.registryScope());
        report.put("extensionAvailability", extensionAvailability);
        report.put("audioExtensions", audioExtensionSectionReport(extensionRegistry));
        report.put("modelFamilyBundle", modelFamilyBundle);
        PluginGates pluginGates = inspection.currentPluginGates(
                extensionRegistry,
                manifest,
                families.keySet(),
                modelFamilyRegistry,
                unifiedRuntimeRegistry,
                ExternalPluginClasspath.inspectPluginDirectories(ctx.externalPluginDirectories()));
        report.put("pluginGates", pluginGatesReport(pluginGates));
        report.put("pluginDoctor", buildPluginDoctorReport(
                pluginScope,
                manifest,
                families,
                modelFamilyRegistry,
                extensionRegistry,
                unifiedRuntimeRegistry));
        report.put("unifiedRuntimes", unifiedRuntimeSectionReport(
                unifiedRuntimeRegistry,
                pluginScope.registryScope(),
                UnifiedRuntimeRequirementResolver.evaluate(
                        modelFamilyRegistry,
                        unifiedRuntimeRegistry,
                        manifest.families())));
        report.put("modelFamilyPlugins", modelFamilyPluginSectionReport(
                families,
                modelFamilyRegistry,
                pluginScope.registryScope()));
        report.put("dynamicPlugins", dynamicPluginSectionReport());
        return report;
    }

    public Map<String, Object> buildPluginDoctorReport(ExternalPluginClasspathScope pluginScope) {
        return buildPluginDoctorReport(pluginScope, inspection.pluginDoctorSnapshot(pluginScope));
    }

    public Map<String, Object> buildPluginDoctorReport(
            ExternalPluginClasspathScope pluginScope,
            ModelFamilyBundleManifest manifest,
            Map<String, ModelFamilyPlugin> modelFamilies,
            ModelFamilyPluginRegistry modelFamilyRegistry,
            ExtensionAvailabilityRegistry extensionRegistry,
            UnifiedRuntimeRegistry unifiedRuntimeRegistry) {
        return buildPluginDoctorReport(pluginScope, inspection.pluginDoctorSnapshot(
                manifest,
                modelFamilies,
                modelFamilyRegistry,
                extensionRegistry,
                unifiedRuntimeRegistry,
                ExternalPluginClasspath.inspectPluginDirectories(ctx.externalPluginDirectories())));
    }

    public Map<String, Object> buildPluginDoctorReport(
            ExternalPluginClasspathScope pluginScope,
            PluginDoctorSnapshot snapshot) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("schemaVersion", JSON_SCHEMA_VERSION);
        report.put("kind", "pluginDoctor");
        report.put("passed", snapshot.pluginGates().passed());
        report.put("status", snapshot.pluginGates().status());
        report.put("summary", inspection.pluginDoctorSummary(pluginScope, snapshot));
        report.put("recommendations", inspection.pluginDoctorRecommendations(pluginScope, snapshot));
        report.put("externalPluginClasspath", pluginScope.displayClasspath());
        report.put("registryScope", pluginScope.registryScope());
        report.put("pluginDirectories", pluginDirectoryReport());

        Map<String, Object> classpath = new LinkedHashMap<>();
        classpath.put("active", pluginScope.active());
        classpath.put("registryScope", pluginScope.registryScope());
        classpath.put("entries", pluginScope.displayClasspath());
        classpath.put("pluginDirectories", pluginDirectoryReport());
        report.put("classpath", classpath);

        report.put("pluginGates", pluginGatesReport(snapshot.pluginGates()));
        report.put("extensionGate", extensionAvailabilityGateReport(snapshot.extensionGate()));
        report.put("modelFamilyGate", modelFamilyBundleGateReport(snapshot.modelFamilyGate()));
        report.put("pluginDirectoryReadiness", PluginDirectoryReadinessReports.report(
                snapshot.pluginDirectoryInspection()));
        putRouteBenchmarkCacheReadiness(report, snapshot.routeBenchmarkCache());
        report.put("unifiedRuntimes", unifiedRuntimeSectionReport(
                snapshot.unifiedRuntimeRegistry(),
                pluginScope.registryScope(),
                snapshot.unifiedRuntimeRequirementCompatibility()));

        Map<String, Object> extensionSummary = new LinkedHashMap<>();
        extensionSummary.put("registryScope", pluginScope.registryScope());
        extensionSummary.put("totals", extensionAvailabilityTotals(snapshot.extensions()));
        extensionSummary.put("ids", inspection.extensionIds(snapshot.extensions()));
        extensionSummary.put("contractViolations", snapshot.extensionRegistry().contractReport().summaries());
        report.put("extensions", extensionSummary);

        Map<String, Object> modelFamilySummary = new LinkedHashMap<>();
        modelFamilySummary.put("registryScope", pluginScope.registryScope());
        modelFamilySummary.put("discoveredCount", snapshot.modelFamilies().size());
        modelFamilySummary.put("selectedCount", snapshot.manifest().families().size());
        modelFamilySummary.put("selectedDiscoveredCount", inspection.selectedDiscoveredFamilyCount(snapshot));
        modelFamilySummary.put("ids", snapshot.modelFamilies().keySet().stream().sorted().toList());
        modelFamilySummary.put("selectedFamilyIds", snapshot.manifest().families());
        modelFamilySummary.put("missingSelectedFamilies",
                snapshot.manifest().missingDiscovered(snapshot.modelFamilies().keySet()));
        modelFamilySummary.put("bundlePreset", snapshot.manifest().hasBundlePreset()
                ? snapshot.manifest().bundlePreset()
                : null);
        modelFamilySummary.put("bundlePresetDescription", snapshot.manifest().displayBundlePreset());
        modelFamilySummary.put("bundleAvailability",
                modelFamilyBundleAvailabilityReport(snapshot.bundleAvailability()));
        modelFamilySummary.put("productionSafety", modelFamilyBundleProductionSafetyReport(snapshot.manifest()));
        modelFamilySummary.put("catalogReadiness", modelFamilyBundleCatalogReadinessReport(snapshot.manifest()));
        modelFamilySummary.put("capabilityTotals",
                modelFamilyCapabilityTotals(snapshot.modelFamilyRegistry().capabilityMatrix()));
        modelFamilySummary.put("directSafetensor",
                modelFamilyRuntimeCompatibilitySummaryReport(snapshot.directSafetensorSummary()));
        report.put("modelFamilies", modelFamilySummary);

        return report;
    }

    public Map<String, Object> kernelReport() {
        KernelPlatform platform = KernelPlatformDetector.detect();

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("platform", platform.name().toLowerCase());
        report.put("displayName", platform.getDisplayName());
        report.put("description", platform.getDescription());
        report.put("gpuAccelerated", platform.isGpu());
        report.put("architecture", System.getProperty("os.arch", "unknown"));
        report.put("osName", System.getProperty("os.name", "unknown"));
        report.put("osVersion", System.getProperty("os.version", ""));
        report.put("javaVersion", System.getProperty("java.version", "unknown"));
        report.put("javaVendor", System.getProperty("java.vendor", "unknown"));
        return report;
    }

    public Map<String, Object> pluginDirectoryReport() {
        ExternalPluginClasspath.PluginDirectoryReport directories = ExternalPluginClasspath
                .pluginDirectoryReport(ctx.externalPluginDirectories());
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("commandDirectories", ExternalPluginClasspath.display(directories.commandDirectories()));
        report.put("configuredDirectories", ExternalPluginClasspath.display(directories.configuredDirectories()));
        report.put("activeDirectories", ExternalPluginClasspath.display(directories.activeDirectories()));
        report.put("defaultDirectory", directories.defaultDirectory().toString());
        report.put("defaultDirectoryExists", directories.defaultDirectoryExists());
        report.put("defaultDirectoryAutoloadEnabled", directories.defaultDirectoryAutoloadEnabled());
        report.put("defaultDirectoryActive", directories.defaultDirectoryActive());
        report.put("jarReadiness", PluginDirectoryReadinessReports.report(
                ExternalPluginClasspath.inspectPluginDirectories(ctx.externalPluginDirectories())));
        if (directories.defaultDirectoryExists() && !directories.defaultDirectoryAutoloadEnabled()
                && directories.commandDirectories().isEmpty()) {
            report.put("hint", "Pass --plugin-dir " + directories.defaultDirectory()
                    + " or set AQLI_PLUGIN_AUTOLOAD_DEFAULT_DIR=true to load the default plugin directory.");
        } else {
            report.put("hint", null);
        }
        return report;
    }

    public Map<String, Object> unifiedRuntimeSectionReport(
            UnifiedRuntimeRegistry registry,
            String registryScope,
            List<UnifiedRuntimeRequirementCompatibility> requirementCompatibilities) {
        UnifiedRuntimeRegistry effectiveRegistry = registry == null
                ? UnifiedRuntimeRegistry.of(List.of())
                : registry;
        List<UnifiedRuntimeRegistry.UnifiedRuntimeReport> runtimes = effectiveRegistry.reports();
        List<UnifiedRuntimeRequirementCompatibility> requirements = requirementCompatibilities == null
                ? List.of()
                : requirementCompatibilities;
        List<UnifiedRuntimeManifestViolation> conflicts = effectiveRegistry.modelTypeConflicts();
        Map<String, Object> section = new LinkedHashMap<>();
        section.put("registryScope", registryScope);
        section.put("runtimeCount", runtimes.size());
        section.put("validCount", runtimes.stream()
                .filter(UnifiedRuntimeRegistry.UnifiedRuntimeReport::valid)
                .count());
        section.put("invalidCount", runtimes.stream()
                .filter(report -> !report.valid())
                .count());
        section.put("productionReadyCount", runtimes.stream()
                .filter(report -> report.manifestAvailable()
                        && report.manifest().productionReady()
                        && report.valid())
                .count());
        section.put("modelTypes", runtimes.stream()
                .filter(UnifiedRuntimeRegistry.UnifiedRuntimeReport::manifestAvailable)
                .flatMap(report -> report.manifest().modelTypes().stream())
                .distinct()
                .sorted()
                .toList());
        section.put("runtimes", runtimes.stream()
                .map(this::unifiedRuntimeReport)
                .toList());
        section.put("conflicts", conflicts.stream()
                .map(this::unifiedRuntimeViolationReport)
                .toList());
        section.put("contractViolations", runtimes.stream()
                .flatMap(report -> report.violations().stream())
                .map(this::unifiedRuntimeViolationReport)
                .toList());
        section.putAll(UnifiedRuntimeRequirementReports.modelFamilyRequirementSection(requirements));
        return section;
    }

    public Map<String, Object> unifiedRuntimeReport(
            UnifiedRuntimeRegistry.UnifiedRuntimeReport runtime) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("runtimeId", runtime.runtimeId());
        report.put("valid", runtime.valid());
        report.put("manifestAvailable", runtime.manifestAvailable());
        report.put("diagnostics", runtime.diagnostics());
        report.put("violations", runtime.violations().stream()
                .map(this::unifiedRuntimeViolationReport)
                .toList());
        UnifiedRuntimeManifest manifest = runtime.manifest();
        if (manifest == null) {
            report.put("displayName", runtime.runtimeId());
            report.put("modelFamilyIds", List.of());
            report.put("modelTypes", List.of());
            report.put("inputModalities", List.of());
            report.put("readiness", "unavailable");
            report.put("readinessReason", runtime.diagnostics());
            report.put("productionReady", false);
            report.put("requiredProcessorFiles", List.of());
            report.put("requiredTokenizerFiles", List.of());
            report.put("metadata", Map.of());
            return report;
        }
        report.put("displayName", manifest.displayName());
        report.put("modelFamilyIds", manifest.modelFamilyIds());
        report.put("modelTypes", manifest.modelTypes());
        report.put("inputModalities", manifest.inputModalities().stream()
                .map(modality -> modality.name().toLowerCase(Locale.ROOT))
                .toList());
        report.put("readiness", manifest.readiness().statusLabel());
        report.put("readinessReason", manifest.readinessReason());
        report.put("productionReady", manifest.productionReady() && runtime.valid());
        report.put("requiredProcessorFiles", manifest.requiredProcessorFiles());
        report.put("requiredTokenizerFiles", manifest.requiredTokenizerFiles());
        report.put("metadata", manifest.metadata());
        return report;
    }

    public Map<String, Object> unifiedRuntimeViolationReport(
            UnifiedRuntimeManifestViolation violation) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("runtimeId", violation.runtimeId());
        report.put("code", violation.code());
        report.put("message", violation.message());
        report.put("summary", violation.summary());
        return report;
    }

    public List<Map<String, Object>> runtimeModuleReports() {
        Set<String> runtimeProviders = inspection.getRuntimeProviderIds();
        return EXTENSIONS.stream()
                .filter(extension -> ctx.showAll() || inspection.isClassPresent(extension.markerClass()))
                .map(extension -> runtimeModuleReport(extension, runtimeProviders))
                .toList();
    }

    public Map<String, Object> runtimeModuleReport(ExtensionDef extension, Set<String> runtimeProviders) {
        boolean packaged = inspection.isClassPresent(extension.markerClass());

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("type", extension.type());
        report.put("name", extension.name());
        report.put("profile", extension.profile());
        report.put("packaged", packaged);
        report.put("providerAvailable", runtimeProviders.contains(extension.providerId()));
        report.put("providerId", extension.providerId());
        report.put("markerClass", extension.markerClass());
        return report;
    }

    public Map<String, Object> runnerPluginSectionReport() {
        Map<String, Object> section = new LinkedHashMap<>();
        Map<String, Object> routeReportSchema = RunnerRouteReportContract.schema();
        section.put("routeReportSchema", routeReportSchema);
        section.put("routeReportSchemaValidation",
                RunnerRouteReportContract.schemaValidationReport(routeReportSchema));
        Map<String, Object> routeReportPayloadSchema = RouteReportPayloadContract.schema();
        section.put("routeReportPayloadSchema", routeReportPayloadSchema);
        section.put("routeReportPayloadSchemaValidation",
                RouteReportPayloadContract.schemaValidationReport(routeReportPayloadSchema));
        Map<String, Object> routePreflightDiagnosticSchema = RoutePreflightDiagnosticContract.schema();
        section.put("routePreflightDiagnosticSchema", routePreflightDiagnosticSchema);
        section.put("routePreflightDiagnosticSchemaValidation",
                RoutePreflightDiagnosticContract.schemaValidationReport(routePreflightDiagnosticSchema));
        Map<String, Object> routeContractBundle = RunnerRouteContractBundle.report();
        section.put("routeContractBundle", routeContractBundle);
        section.put("routeContractBundleValidation",
                RunnerRouteContractBundle.validationReport(routeContractBundle));
        section.put("selectionPolicy", RunnerRoutePolicyContract.report());
        putRouteBenchmarkCacheReadiness(section, inspection.routeBenchmarkCacheReadinessReport());
        try {
            section.put("plugins", inspection.collectRunnerPlugins().values().stream()
                    .map(this::runnerPluginReport)
                    .toList());
            section.put("error", null);
        } catch (Exception e) {
            section.put("plugins", List.of());
            section.put("error", e.getMessage());
        }
        return section;
    }

    public void putRouteBenchmarkCacheReadiness(
            Map<String, Object> report,
            Map<String, Object> routeBenchmarkCache) {
        Map<String, Object> routeBenchmarkCacheSchema = RouteBenchmarkCacheReportContract.schema();
        report.put("routeBenchmarkCacheReportSchema", routeBenchmarkCacheSchema);
        report.put("routeBenchmarkCacheReportSchemaValidation",
                RouteBenchmarkCacheReportContract.schemaValidationReport(routeBenchmarkCacheSchema));
        report.put("routeBenchmarkCacheReportValidation",
                RouteBenchmarkCacheReportContract.reportValidationReport(routeBenchmarkCache));
        report.put("routeBenchmarkCache", routeBenchmarkCache);
    }

    public Map<String, Object> runnerPluginReport(RunnerPlugin plugin) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("id", plugin.id());
        report.put("name", plugin.name());
        report.put("version", plugin.version());
        report.put("format", plugin.format());
        report.put("status", "active");
        report.put("priority", plugin.priority());
        report.put("supportedFormats", plugin.supportedFormats());
        report.put("supportedArchitectures", plugin.supportedArchitectures());
        return report;
    }

    public Map<String, Object> modelFamilyBundleReport(
            ModelFamilyBundleManifest manifest,
            Map<String, ModelFamilyPlugin> discoveredFamilies,
            ModelFamilyPluginRegistry registry,
            String registryScope) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("present", manifest.present());
        report.put("modelFamilyRegistryScope", registryScope);
        report.put("schemaVersion", manifest.schemaVersion());
        report.put("fingerprint", manifest.bundleFingerprint());
        report.put("detached", manifest.detached());
        report.put("countConsistencyProblems", manifest.countConsistencyProblems());
        report.put("bundlePreset", manifest.hasBundlePreset() ? manifest.bundlePreset() : null);
        report.put("availableBundlePresets", manifest.availableBundlePresets());
        report.put("activeBundlePreset", manifest.activeBundlePreset()
                .map(this::modelFamilyBundlePresetReport)
                .orElse(null));
        report.put("requiresDirectSafetensorRuntime", manifest.requiresDirectSafetensorRuntime());
        report.put("productionSafety", modelFamilyBundleProductionSafetyReport(manifest));
        report.put("catalogReadiness", modelFamilyBundleCatalogReadinessReport(manifest));
        report.put("activeBundlePresetConformance",
                modelFamilyBundlePresetConformanceReport(manifest.activeBundlePresetConformance()));
        report.put("selectorSource", manifest.selectorSource());
        report.put("explicitSelectors", manifest.explicitSelectors());
        report.put("presetSelectors", manifest.presetSelectors());
        report.put("defaultSelectors", manifest.defaultSelectors());
        report.put("policySource", manifest.policySource());
        report.put("presetRequiredFamilies", manifest.presetRequiredFamilies());
        report.put("presetForbiddenFamilies", manifest.presetForbiddenFamilies());
        report.put("presetRequiredAliases", manifest.presetRequiredAliases());
        report.put("presetForbiddenAliases", manifest.presetForbiddenAliases());
        report.put("explicitRequiredFamilies", manifest.explicitRequiredFamilies());
        report.put("explicitForbiddenFamilies", manifest.explicitForbiddenFamilies());
        report.put("explicitRequiredAliases", manifest.explicitRequiredAliases());
        report.put("explicitForbiddenAliases", manifest.explicitForbiddenAliases());
        report.put("requiredFamilies", manifest.bundlePolicy().requiredFamilies());
        report.put("forbiddenFamilies", manifest.bundlePolicy().forbiddenFamilies());
        report.put("requiredAliases", manifest.bundlePolicy().requiredAliases());
        report.put("forbiddenAliases", manifest.bundlePolicy().forbiddenAliases());
        report.put("policyStatus", modelFamilyBundlePolicyStatusReport(manifest.bundlePolicy()));
        report.put("policyViolations", modelFamilyBundlePolicyViolationsReport(manifest.bundlePolicy().violations()));
        report.put("fixtureStatus", modelFamilyBundleFixtureStatusReport(manifest.fixtureStatus()));
        PluginAvailabilityChecker.ModelFamilyBundleAvailability availability = PluginAvailabilityChecker
                .modelFamilyBundleAvailability(manifest, discoveredFamilies.keySet());
        report.put("availabilityStatus", modelFamilyBundleAvailabilityReport(availability));
        report.put("gate", modelFamilyBundleGateReport(
                PluginAvailabilityChecker.modelFamilyBundleGate(
                        manifest,
                        discoveredFamilies.keySet(),
                        registry)));
        report.put("runtimeCompatibility", modelFamilyBundleRuntimeCompatibilityReport(manifest, registry));
        report.put("tokenizerCoverage", modelFamilyTokenizerCoverageReport(
                discoveredFamilies,
                manifest.families(),
                manifest.tokenizerMetadataPendingFamilies(),
                manifest.tokenizerMetadataPendingReasons()));
        report.put("selectors", manifest.selectors());
        report.put("requestedFamilies", manifest.requestedFamilies());
        report.put("requestedProfiles", manifest.requestedProfiles());
        report.put("requestedAliases", manifest.requestedAliases());
        report.put("reservedSelectors", manifest.reservedSelectors());
        report.put("unknownSelectors", manifest.unknownSelectors());
        report.put("families", manifest.families());
        report.put("profiles", manifest.profiles());
        report.put("availableFamilies", manifest.availableFamilies());
        report.put("availableProfiles", manifest.availableProfiles());
        report.put("availableSelectors", manifest.availableSelectors());
        report.put("tokenizerMetadataPendingFamilies", manifest.tokenizerMetadataPendingFamilies());
        report.put("tokenizerMetadataPendingReasons", manifest.tokenizerMetadataPendingReasons());
        report.put("bundlePresets", manifest.bundlePresets().stream()
                .map(this::modelFamilyBundlePresetReport)
                .toList());
        report.put("bundleAliases", manifest.bundleAliasCoverage().stream()
                .map(this::modelFamilyBundleAliasReport)
                .toList());
        report.put("completeAliases", manifest.completeBundleAliases().stream()
                .map(ModelFamilyBundleManifest.BundleAliasCoverage::id)
                .toList());
        report.put("partialAliases", manifest.partialBundleAliases().stream()
                .map(ModelFamilyBundleManifest.BundleAliasCoverage::id)
                .toList());
        report.put("omittedFamilies", manifest.omittedFamilies());
        report.put("omittedFamiliesWithProfiles", manifest.omittedFamiliesWithProfiles());
        report.put("missingDiscovered", manifest.missingDiscovered(discoveredFamilies.keySet()));
        report.put("selection", modelFamilySelectionReport(manifest, discoveredFamilies));
        return report;
    }

    public Map<String, Object> modelFamilyBundleFixtureStatusReport(
            ModelFamilyBundleManifest.FixtureStatus fixtureStatus) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("known", fixtureStatus.statusKnown());
        report.put("passed", fixtureStatus.passed());
        report.put("status", fixtureStatus.statusLabel());
        report.put("summary", fixtureStatus.compactStatus());
        report.put("requiredSelectors", fixtureStatus.requiredSelectors());
        report.put("requiredFamilies", fixtureStatus.requiredFamilies());
        report.put("requiredFingerprint", fixtureStatus.requiredFingerprint());
        report.put("inventoryFingerprint", fixtureStatus.inventoryFingerprint());
        report.put("availableFamilyCount", fixtureStatus.availableFamilyCount());
        report.put("fixtureFamilyCount", fixtureStatus.fixtureFamilyCount());
        report.put("requiredFamilyCount", fixtureStatus.requiredFamilyCount());
        report.put("requiredPassedCount", fixtureStatus.requiredPassedCount());
        report.put("missingRequiredCount", fixtureStatus.missingRequiredCount());
        report.put("problemFamilyCount", fixtureStatus.problemFamilyCount());
        report.put("missingRequiredFamilies", fixtureStatus.missingRequiredFamilies());
        report.put("problemFamilies", fixtureStatus.problemFamilies());
        return report;
    }

    public Map<String, Object> modelFamilyBundleAvailabilityReport(
            PluginAvailabilityChecker.ModelFamilyBundleAvailability availability) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("present", availability.present());
        report.put("detached", availability.detached());
        report.put("healthy", availability.healthy());
        report.put("status", availability.status());
        report.put("summary", availability.compactSummary());
        report.put("selectedFamilyCount", availability.selectedFamilyCount());
        report.put("discoveredSelectedFamilyCount", availability.discoveredSelectedFamilyCount());
        report.put("missingSelectedFamilyCount", availability.missingSelectedFamilyCount());
        report.put("omittedFamilyCount", availability.omittedFamilyCount());
        report.put("policyStatus", availability.policyStatus());
        report.put("policyViolationCount", availability.policyViolationCount());
        report.put("productionSafetyStatus", availability.productionSafetyStatus());
        report.put("productionSafetyPassed", availability.productionSafetyPassed());
        report.put("productionPendingTokenizerFamilies", availability.productionPendingTokenizerFamilies());
        report.put("catalogReadinessStatus", availability.catalogReadinessStatus());
        report.put("catalogReadinessPassed", availability.catalogReadinessPassed());
        report.put("productionReadinessPendingCount", availability.productionReadinessPendingCount());
        report.put("directSafetensorPendingCount", availability.directSafetensorPendingCount());
        report.put("productionReadinessPendingFamilies", availability.productionReadinessPendingFamilies());
        report.put("directSafetensorPendingFamilies", availability.directSafetensorPendingFamilies());
        report.put("fixtureStatus", availability.fixtureStatus());
        report.put("fixturePassed", availability.fixturePassed());
        report.put("fixtureMissingRequiredCount", availability.fixtureMissingRequiredCount());
        report.put("fixtureProblemFamilyCount", availability.fixtureProblemFamilyCount());
        report.put("presetConformanceStatus", availability.presetConformanceStatus());
        report.put("problems", availability.problems());
        report.put("remediationHints", availability.remediationHints());
        report.put("missingSelectedFamilies", availability.missingSelectedFamilies());
        report.put("omittedFamilies", availability.omittedFamilies());
        report.put("fixtureMissingRequiredFamilies", availability.fixtureMissingRequiredFamilies());
        report.put("fixtureProblemFamilies", availability.fixtureProblemFamilies());
        return report;
    }

    public Map<String, Object> modelFamilyBundleProductionSafetyReport(ModelFamilyBundleManifest manifest) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("tokenizerMetadataRequired", manifest.productionTokenizerMetadataRequired());
        report.put("tokenizerMetadataReady", manifest.productionTokenizerMetadataReady());
        report.put("passed", manifest.productionSafetyPassed());
        report.put("status", manifest.productionSafetyStatusLabel());
        report.put("summary", manifest.displayProductionSafetyStatus());
        report.put("pendingTokenizerFamilyCount", manifest.selectedTokenizerMetadataPendingFamilies().size());
        report.put("pendingTokenizerFamilies", manifest.selectedTokenizerMetadataPendingFamilies());
        report.put("pendingTokenizerReasons", manifest.selectedTokenizerMetadataPendingReasons());
        return report;
    }

    public Map<String, Object> modelFamilyBundleCatalogReadinessReport(ModelFamilyBundleManifest manifest) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("statusKnown", manifest.catalogReadinessStatusKnown());
        report.put("passed", manifest.catalogReadinessPassed());
        report.put("status", manifest.catalogReadinessStatusLabel());
        report.put("summary", manifest.displayCatalogReadinessStatus());
        report.put("productionReadinessPendingCount", manifest.productionReadinessPendingCount());
        report.put("directSafetensorPendingCount", manifest.directSafetensorPendingCount());
        report.put("productionReadinessPendingFamilies", manifest.productionReadinessPendingFamilies());
        report.put("directSafetensorPendingFamilies", manifest.directSafetensorPendingFamilies());
        return report;
    }

    public Map<String, Object> modelFamilyBundleGateReport(ModelFamilyBundleGate gate) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("passed", gate.passed());
        report.put("failed", gate.failed());
        report.put("status", gate.status());
        report.put("violationCount", gate.violationCount());
        report.put("violations", gate.violations());
        report.put("contractCategoryCounts", gate.contractCategoryCounts());
        report.put("contractRemediationHints", gate.contractRemediationHints());
        report.put("failOnModelFamilyGate", ctx.failOnModelFamilyGate());
        return report;
    }

    public Map<String, Object> pluginGatesReport(PluginGates gates) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("passed", gates.passed());
        report.put("failed", gates.failed());
        report.put("status", gates.status());
        report.put("violationCount", gates.violationCount());
        report.put("violations", gates.violations());
        report.put("violationCategories", PluginGateViolationReports.categories(gates));
        report.put("extensionStatus", gates.extensionStatus());
        report.put("modelFamilyStatus", gates.modelFamilyStatus());
        report.put("extensionViolationCount", gates.extensionViolationCount());
        report.put("modelFamilyViolationCount", gates.modelFamilyViolationCount());
        report.put("modelFamilyContractCategoryCounts", gates.modelFamilyContractCategoryCounts());
        report.put("modelFamilyContractRemediationHints", gates.modelFamilyContractRemediationHints());
        report.put("failOnPluginGates", ctx.failOnPluginGates());
        return report;
    }

    public Map<String, Object> modelFamilyBundlePresetReport(ModelFamilyBundleManifest.BundlePreset preset) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("id", preset.id());
        report.put("description", preset.description());
        report.put("selectors", preset.selectors());
        report.put("requiredFamilies", preset.requiredFamilies());
        report.put("forbiddenFamilies", preset.forbiddenFamilies());
        report.put("requiredAliases", preset.requiredAliases());
        report.put("forbiddenAliases", preset.forbiddenAliases());
        report.put("selectedFamilies", preset.selectedFamilies());
        report.put("selectedCount", preset.selectedCount());
        Map<String, Object> productionSafety = new LinkedHashMap<>();
        productionSafety.put("known", preset.productionSafetyStatusKnown());
        productionSafety.put("tokenizerMetadataRequired", preset.productionTokenizerMetadataRequired());
        productionSafety.put("tokenizerMetadataReady", preset.productionTokenizerMetadataReady());
        productionSafety.put("passed", preset.productionSafetyPassed());
        productionSafety.put("status", preset.productionSafetyStatusLabel());
        productionSafety.put("summary", preset.productionSafetyCompactStatus());
        productionSafety.put("violationCount", preset.productionSafetyViolationCount());
        productionSafety.put("pendingTokenizerFamilyCount", preset.pendingTokenizerFamilies().size());
        productionSafety.put("pendingTokenizerFamilies", preset.pendingTokenizerFamilies());
        productionSafety.put("pendingTokenizerReasons", preset.pendingTokenizerReasons());
        report.put("productionSafety", productionSafety);
        Map<String, Object> policyStatus = new LinkedHashMap<>();
        policyStatus.put("known", preset.policyStatusKnown());
        policyStatus.put("passed", preset.policyPassed());
        policyStatus.put("status", preset.policyStatusLabel());
        policyStatus.put("violationCount", preset.policyViolationCount());
        report.put("policyStatus", policyStatus);
        report.put("policyViolations", modelFamilyBundlePolicyViolationsReport(preset.policyViolations()));
        return report;
    }

    public Map<String, Object> modelFamilyBundlePresetConformanceReport(
            ModelFamilyBundleManifest.BundlePresetConformance conformance) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("presetId", conformance.hasPreset() ? conformance.presetId() : null);
        report.put("presetMetadataPresent", conformance.presetMetadataPresent());
        report.put("status", conformance.statusLabel());
        report.put("summary", conformance.compactSummary());
        report.put("matchesPreset", conformance.matchesPreset());
        report.put("cleanPresetBuild", conformance.cleanPresetBuild());
        report.put("selectorsMatch", conformance.selectorsMatch());
        report.put("policyInputsMatch", conformance.policyInputsMatch());
        report.put("explicitSelectorOverride", conformance.explicitSelectorOverride());
        report.put("explicitPolicyOverride", conformance.explicitPolicyOverride());
        report.put("selectorAdditions", conformance.selectorAdditions());
        report.put("selectorOmissions", conformance.selectorOmissions());
        report.put("requiredFamilyAdditions", conformance.requiredFamilyAdditions());
        report.put("requiredFamilyOmissions", conformance.requiredFamilyOmissions());
        report.put("forbiddenFamilyAdditions", conformance.forbiddenFamilyAdditions());
        report.put("forbiddenFamilyOmissions", conformance.forbiddenFamilyOmissions());
        report.put("requiredAliasAdditions", conformance.requiredAliasAdditions());
        report.put("requiredAliasOmissions", conformance.requiredAliasOmissions());
        report.put("forbiddenAliasAdditions", conformance.forbiddenAliasAdditions());
        report.put("forbiddenAliasOmissions", conformance.forbiddenAliasOmissions());
        return report;
    }

    public Map<String, Object> modelFamilyBundlePolicyStatusReport(ModelFamilyBundleManifest.BundlePolicy policy) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("known", policy.statusKnown());
        report.put("passed", policy.passed());
        report.put("status", policy.statusLabel());
        report.put("violationCount", policy.violationCount());
        return report;
    }

    public Map<String, Object> modelFamilyBundlePolicyViolationsReport(
            ModelFamilyBundleManifest.BundlePolicyViolations violations) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("missingRequired", violations.missingRequiredFamilies());
        report.put("selectedForbidden", violations.selectedForbiddenFamilies());
        report.put("missingRequiredAliases",
                aliasFamilyMapReport(violations.missingRequiredAliases(), "missingFamilies"));
        report.put("selectedForbiddenAliases",
                aliasFamilyMapReport(violations.selectedForbiddenAliases(), "selectedFamilies"));
        return report;
    }

    public List<Map<String, Object>> aliasFamilyMapReport(Map<String, List<String>> values, String familyField) {
        return values.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> {
                    Map<String, Object> report = new LinkedHashMap<>();
                    report.put("alias", entry.getKey());
                    report.put(familyField, entry.getValue());
                    return report;
                })
                .toList();
    }

    public Map<String, Object> modelFamilyBundleAliasReport(ModelFamilyBundleManifest.BundleAliasCoverage alias) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("id", alias.id());
        report.put("description", alias.description());
        report.put("families", alias.families());
        report.put("familyCount", alias.familyCount());
        report.put("selectedFamilies", alias.selectedFamilies());
        report.put("selectedCount", alias.selectedCount());
        report.put("missingFamilies", alias.missingFamilies());
        report.put("missingCount", alias.missingCount());
        report.put("complete", alias.complete());
        report.put("partial", alias.partial());
        return report;
    }

    public List<Map<String, Object>> modelFamilySelectionReport(ModelFamilyBundleManifest manifest,
            Map<String, ModelFamilyPlugin> discoveredFamilies) {
        LinkedHashSet<String> familyIds = new LinkedHashSet<>(manifest.availableFamilies());
        familyIds.addAll(manifest.families());
        familyIds.addAll(discoveredFamilies.keySet());

        return familyIds.stream()
                .map(familyId -> modelFamilySelectionEntry(familyId, manifest, discoveredFamilies))
                .toList();
    }

    public Map<String, Object> modelFamilySelectionEntry(String familyId,
            ModelFamilyBundleManifest manifest,
            Map<String, ModelFamilyPlugin> discoveredFamilies) {
        String normalizedId = inspection.normalizeModelFamilyId(familyId);
        ModelFamilyPlugin discovered = inspection.modelFamilyPluginById(discoveredFamilies, normalizedId);
        String profile = manifest.familyProfiles().get(normalizedId);
        if ((profile == null || profile.isBlank()) && discovered != null) {
            profile = discovered.supportReport().bundleProfile().key();
        }

        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("id", normalizedId);
        entry.put("selected", manifest.isFamilySelected(normalizedId));
        entry.put("discovered", discovered != null);
        entry.put("profile", profile);
        entry.put("path", manifest.familyPaths().get(normalizedId));
        return entry;
    }

    public Map<String, Object> modelFamilyPluginSectionReport(
            Map<String, ModelFamilyPlugin> families,
            ModelFamilyPluginRegistry registry,
            String registryScope) {
        Map<String, Object> section = new LinkedHashMap<>();
        List<ModelFamilyCapabilityMatrixEntry> matrix = registry.capabilityMatrix();
        section.put("modelFamilyRegistryScope", registryScope);
        section.put("plugins", families.values().stream()
                .map(this::modelFamilyPluginReport)
                .toList());
        section.put("capabilityMatrix", matrix.stream()
                .map(this::modelFamilyCapabilityMatrixReport)
                .toList());
        section.put("capabilityTotals", modelFamilyCapabilityTotals(matrix));
        section.put("tokenizerCoverage", modelFamilyTokenizerCoverageReport(families));
        section.put("runtimeManifests", registry.all().stream()
                .flatMap(p -> {
                    try {
                        return java.util.stream.Stream.of(p.runtimeManifest());
                    } catch (Exception e) {
                        return java.util.stream.Stream.empty();
                    }
                })
                .map(this::modelFamilyRuntimeManifestReport)
                .toList());
        section.put("runtimeCompatibility", modelFamilyRuntimeCompatibilityReport(registry));
        Map<String, Object> resolutionReportSchema = ModelFamilyResolutionReportContract.schema();
        section.put("resolutionReportSchema", resolutionReportSchema);
        section.put("resolutionReportSchemaValidation",
                ModelFamilyResolutionReportContract.schemaValidationReport(resolutionReportSchema));
        section.put("conflicts", registry.modelTypeConflicts().stream()
                .map(conflict -> {
                    Map<String, Object> report = new LinkedHashMap<>();
                    report.put("claimType", conflict.claimType());
                    report.put("claim", conflict.claim());
                    report.put("familyIds", conflict.familyIds());
                    report.put("summary",
                            conflict.claimType() + " '" + conflict.claim() + "' claimed by " + conflict.familyIds());
                    return report;
                })
                .toList());
        List<ModelFamilyContractViolation> contractViolations = registry.contractViolations();
        Map<String, Object> contractReport = ModelFamilyContractViolationReports.summary(contractViolations);
        section.put("contract", contractReport);
        section.put("contractValidation", ModelFamilyContractViolationReports.validationReport(contractReport));
        section.put("contractViolationCategories",
                ModelFamilyContractViolationReports.categories(contractViolations));
        section.put("contractViolations", registry.contractViolations().stream()
                .map(ModelFamilyContractViolationReports::violationReport)
                .toList());
        return section;
    }

    public Map<String, Object> modelFamilyPluginReport(ModelFamilyPlugin plugin) {
        ModelFamilySupportReport report = plugin.supportReport();
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("id", report.id());
        value.put("displayName", report.displayName());
        value.put("modelTypes", report.modelTypes());
        value.put("architectureClassNames", report.architectureClassNames());
        value.put("architectureAdapterIds", report.architectureAdapterIds());
        value.put("tokenizerProfileIds", report.tokenizerProfileIds());
        value.put("tokenizerKinds", report.tokenizerKinds().stream()
                .map(kind -> kind.name().toLowerCase())
                .toList());
        value.put("bundleProfile", report.bundleProfile().key());
        value.put("defaultBundle", report.defaultBundle());
        value.put("capabilities", report.capabilities().stream()
                .map(capability -> capability.name().toLowerCase())
                .toList());
        value.put("directSafetensorStatus", report.directSafetensorStatus().name().toLowerCase());
        value.put("directSafetensorReady", report.directSafetensorReady());
        value.put("directSafetensorLabel", report.directSafetensorStatus().name().toLowerCase(Locale.ROOT));
        value.put("directSafetensorReason", report.directSafetensorReason());
        value.put("directSafetensorCaveats", report.directSafetensorCaveats());
        value.put("unifiedRuntimeRequirements", plugin.runtimeManifest().unifiedRuntimeRequirements().stream()
                .map(this::modelFamilyUnifiedRuntimeRequirementReport)
                .toList());
        value.put("metadata", report.metadata());
        return value;
    }

    public Map<String, Object> modelFamilyTokenizerCoverageReport(Map<String, ModelFamilyPlugin> families) {
        return modelFamilyTokenizerCoverageReport(families, List.copyOf(families.keySet()));
    }

    public Map<String, Object> modelFamilyTokenizerCoverageReport(
            Map<String, ModelFamilyPlugin> families,
            List<String> familyIds) {
        return modelFamilyTokenizerCoverageReport(families, familyIds, List.of(), Map.of());
    }

    public Map<String, Object> modelFamilyTokenizerCoverageReport(
            Map<String, ModelFamilyPlugin> families,
            List<String> familyIds,
            List<String> pendingMetadataFamilyIds,
            Map<String, String> pendingMetadataReasons) {
        List<String> normalizedFamilyIds = familyIds == null
                ? List.copyOf(families.keySet())
                : familyIds.stream()
                        .map(ExtensionsInspectionSupport::normalizeModelFamilyId)
                        .distinct()
                        .toList();
        Set<String> normalizedPendingFamilyIds = new LinkedHashSet<>();
        if (pendingMetadataFamilyIds != null) {
            pendingMetadataFamilyIds.stream()
                    .map(ExtensionsInspectionSupport::normalizeModelFamilyId)
                    .filter(id -> !id.isBlank())
                    .forEach(normalizedPendingFamilyIds::add);
        }
        Map<String, String> normalizedPendingReasons = new LinkedHashMap<>();
        if (pendingMetadataReasons != null) {
            pendingMetadataReasons.forEach((familyId, reason) -> {
                String normalizedId = inspection.normalizeModelFamilyId(familyId);
                if (!normalizedId.isBlank() && reason != null && !reason.isBlank()) {
                    normalizedPendingReasons.put(normalizedId, reason);
                }
            });
        }
        List<String> readyFamilyIds = new ArrayList<>();
        List<String> pendingFamilyIds = new ArrayList<>();
        List<String> missingFamilyIds = new ArrayList<>();
        List<String> undiscoveredFamilyIds = new ArrayList<>();
        Map<String, Integer> tokenizerKindCounts = new java.util.TreeMap<>();

        for (String familyId : normalizedFamilyIds) {
            boolean tokenizerMetadataPending = normalizedPendingFamilyIds.contains(familyId);
            ModelFamilyPlugin plugin = inspection.modelFamilyPluginById(families, familyId);
            if (plugin == null) {
                undiscoveredFamilyIds.add(familyId);
                if (tokenizerMetadataPending) {
                    pendingFamilyIds.add(familyId);
                }
                continue;
            }
            var report = plugin.supportReport();
            if (report.tokenizerKinds().isEmpty()) {
                if (tokenizerMetadataPending) {
                    pendingFamilyIds.add(familyId);
                } else {
                    missingFamilyIds.add(familyId);
                }
                continue;
            }
            readyFamilyIds.add(familyId);
            report.tokenizerKinds().forEach(kind -> {
                String key = kind.name().toLowerCase();
                tokenizerKindCounts.merge(key, 1, Integer::sum);
            });
        }

        Map<String, Object> coverage = new LinkedHashMap<>();
        coverage.put("familyCount", normalizedFamilyIds.size());
        coverage.put("discoveredFamilyCount", normalizedFamilyIds.size() - undiscoveredFamilyIds.size());
        coverage.put("tokenizerMetadataReadyCount", readyFamilyIds.size());
        coverage.put("tokenizerMetadataPendingCount", pendingFamilyIds.size());
        coverage.put("tokenizerMetadataMissingCount", missingFamilyIds.size());
        coverage.put("undiscoveredFamilyCount", undiscoveredFamilyIds.size());
        coverage.put("readyFamilyIds", readyFamilyIds);
        coverage.put("pendingFamilyIds", pendingFamilyIds);
        coverage.put("missingFamilyIds", missingFamilyIds);
        coverage.put("undiscoveredFamilyIds", undiscoveredFamilyIds);
        coverage.put("pendingReasons", pendingReasonsForCoverage(pendingFamilyIds, normalizedPendingReasons));
        coverage.put("tokenizerKindCounts", new LinkedHashMap<>(tokenizerKindCounts));
        return coverage;
    }

    public Map<String, String> pendingReasonsForCoverage(
            List<String> pendingFamilyIds,
            Map<String, String> pendingMetadataReasons) {
        Map<String, String> reasons = new LinkedHashMap<>();
        for (String familyId : pendingFamilyIds) {
            String reason = pendingMetadataReasons.get(familyId);
            if (reason != null && !reason.isBlank()) {
                reasons.put(familyId, reason);
            }
        }
        return reasons;
    }

    public Map<String, Object> modelFamilyRuntimeManifestReport(ModelFamilyRuntimeManifest manifest) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("familyId", manifest.familyId());
        value.put("modelTypes", manifest.modelTypes());
        value.put("architectureAdapterIds", manifest.architectureAdapterIds());
        value.put("tokenizerProfileIds", manifest.tokenizerProfileIds());
        value.put("tokenizerReady", manifest.tokenizerReady());
        value.put("chatTemplateIds", manifest.chatTemplateIds());
        value.put("chatTemplateReady", manifest.chatTemplateReady());
        value.put("bundleProfile", manifest.bundleProfile() != null ? manifest.bundleProfile().key() : "unknown");
        value.put("directSafetensorStatus", manifest.directSafetensorStatus().name().toLowerCase());
        value.put("directSafetensorReady", manifest.directSafetensorReady());
        value.put("unifiedRuntimeRequired", manifest.requiresUnifiedRuntime());
        value.put("unifiedRuntimeRequirements", manifest.unifiedRuntimeRequirements().stream()
                .map(this::modelFamilyUnifiedRuntimeRequirementReport)
                .toList());
        return value;
    }

    public Map<String, Object> modelFamilyUnifiedRuntimeRequirementReport(
            ModelFamilyUnifiedRuntimeRequirement requirement) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("modelType", requirement.modelType());
        report.put("requiredInputModalities", requirement.requiredInputModalities());
        report.put("productionReadyRequired", requirement.productionReadyRequired());
        report.put("reason", requirement.reason());
        report.put("metadata", requirement.metadata());
        return report;
    }

    public Map<String, Object> modelFamilyRuntimeCompatibilityReport(ModelFamilyPluginRegistry registry) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("directSafetensorSummary", modelFamilyRuntimeCompatibilitySummaryReport(
                registry.directSafetensorCompatibilitySummary()));
        value.put("directSafetensor", registry.directSafetensorCompatibilities().stream()
                .map(this::modelFamilyDirectSafetensorCompatibilityReport)
                .toList());
        return value;
    }

    public Map<String, Object> modelFamilyBundleRuntimeCompatibilityReport(
            ModelFamilyBundleManifest manifest,
            ModelFamilyPluginRegistry registry) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("requiresDirectSafetensorRuntime", manifest.requiresDirectSafetensorRuntime());
        value.put("selectedFamilyIds", manifest.families());
        value.put("selectedDirectSafetensorSummary", modelFamilyRuntimeCompatibilitySummaryReport(
                registry.directSafetensorCompatibilitySummaryForFamilies(manifest.families())));
        value.put("selectedDirectSafetensor",
                registry.directSafetensorCompatibilities().stream()
                        .filter(c -> manifest.families().stream()
                                .anyMatch(id -> c.modelFamily().familyIds().contains(id)))
                        .map(this::modelFamilyDirectSafetensorCompatibilityReport)
                        .toList());
        return value;
    }

    public Map<String, Object> modelFamilyRuntimeCompatibilitySummaryReport(
            ModelFamilyRuntimeCompatibilitySummary summary) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("familyCount", summary.familyCount());
        value.put("compatibleFamilyIds", summary.compatibleFamilyIds());
        value.put("problemCounts", summary.problemCounts());
        value.put("empty", summary.empty());
        return value;
    }

    public Map<String, Object> modelFamilyDirectSafetensorCompatibilityReport(
            ModelFamilyRuntimeCompatibility compatibility) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("compatible", compatibility.compatible());
        value.put("problemCodes", compatibility.problemCodes());
        value.put("remediationHints", compatibility.remediationHints());
        value.put("familyIds", compatibility.modelFamily().familyIds());
        value.put("modelType", compatibility.modelFamily().modelType());
        value.put("architectureClassName", compatibility.modelFamily().architectureClassName());
        value.put("selectedArchitectureAdapterId", compatibility.selectedArchitectureAdapterId());
        value.put("selectedArchitectureAdapterBy", compatibility.selectedArchitectureAdapterBy());
        return value;
    }

    public Map<String, Object> modelFamilyCapabilityMatrixReport(ModelFamilyCapabilityMatrixEntry entry) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("id", entry.id());
        value.put("familyId", entry.familyId());
        value.put("bundleProfile", entry.bundleProfile() != null ? entry.bundleProfile().key() : "unknown");
        value.put("causalLm", entry.causalLm());
        value.put("tokenizer", entry.tokenizer());
        value.put("multimodal", entry.multimodal());
        value.put("systemPrompt", entry.systemPrompt());
        value.put("moe", entry.moe());
        value.put("architectureAdapterPresent", entry.architectureAdapterPresent());
        value.put("directSafetensorReady", entry.directSafetensorReady());
        value.put("summary", entry.compactSummary());
        return value;
    }

    public Map<String, Object> modelFamilyCapabilityTotals(List<ModelFamilyCapabilityMatrixEntry> matrix) {
        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("families", matrix.size());
        totals.put("tokenizer", count(matrix, ModelFamilyCapabilityMatrixEntry::tokenizer));
        totals.put("multimodal", count(matrix, ModelFamilyCapabilityMatrixEntry::multimodal));
        totals.put("causalLm", count(matrix, ModelFamilyCapabilityMatrixEntry::causalLm));
        totals.put("systemPrompt", count(matrix, ModelFamilyCapabilityMatrixEntry::systemPrompt));
        totals.put("moe", count(matrix, ModelFamilyCapabilityMatrixEntry::moe));
        totals.put("architectureAdapterFamilies",
                count(matrix, ModelFamilyCapabilityMatrixEntry::architectureAdapterPresent));
        totals.put("directSafetensorReady", count(matrix, ModelFamilyCapabilityMatrixEntry::directSafetensorReady));
        return totals;
    }

    public long count(List<ModelFamilyCapabilityMatrixEntry> matrix,
            Predicate<ModelFamilyCapabilityMatrixEntry> test) {
        return matrix.stream().filter(test).count();
    }

    public Map<String, Object> dynamicPluginSectionReport() {
        Map<String, Object> section = new LinkedHashMap<>();
        try {
            List<tech.kayys.aqli.spi.plugin.AqliPlugin.PluginMetadata> plugins = ctx.sdk().listPlugins();
            section.put("plugins", plugins == null ? List.of()
                    : plugins.stream()
                            .map(plugin -> {
                                Map<String, Object> report = new LinkedHashMap<>();
                                report.put("id", plugin.id());
                                report.put("version", plugin.version());
                                report.put("implementationClass", plugin.implementationClass());
                                report.put("order", plugin.order());
                                return report;
                            })
                            .toList());
            section.put("error", null);
        } catch (Exception e) {
            section.put("plugins", List.of());
            section.put("error", e.getMessage());
        }
        return section;
    }

    public Map<String, Object> extensionAvailabilitySectionReport(
            ExtensionAvailabilityRegistry registry,
            String registryScope) {
        List<ExtensionAvailability> extensions = registry.availabilityReports();
        Map<String, Object> byId = new LinkedHashMap<>();
        Map<String, List<Map<String, Object>>> byKind = new LinkedHashMap<>();
        List<Map<String, Object>> reports = extensions.stream()
                .map(this::extensionAvailabilityReport)
                .peek(report -> {
                    byId.put(report.get("id").toString(), report);
                    String kind = report.get("kind").toString();
                    byKind.computeIfAbsent(kind, ignored -> new java.util.ArrayList<>()).add(report);
                })
                .toList();

        Map<String, Object> section = new LinkedHashMap<>();
        section.put("extensionRegistryScope", registryScope);
        section.put("extensions", reports);
        section.put("byId", byId);
        section.put("byKind", byKind);
        section.put("totals", extensionAvailabilityTotals(extensions));
        ExtensionAvailabilityPolicy.Result policy = ExtensionAvailabilityPolicy.fromRuntimeConfiguration()
                .evaluate(extensions);
        section.put("policy", extensionAvailabilityPolicyReport(policy));
        ExtensionAvailabilityContractReport contract = registry.contractReport();
        section.put("contract", extensionAvailabilityContractReport(contract));
        section.put("contractViolations", contract.violations().stream()
                .map(this::extensionAvailabilityContractViolationReport)
                .toList());
        section.put("gate", extensionAvailabilityGateReport(ExtensionAvailabilityGate.evaluate(policy, contract)));
        return section;
    }

    public Map<String, Object> extensionAvailabilityGateReport(ExtensionAvailabilityGate gate) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("passed", gate.passed());
        report.put("failed", !gate.passed());
        report.put("status", gate.status());
        report.put("violationCount", gate.violationCount());
        report.put("violations", gate.violations());
        report.put("failOnExtensionGate", ctx.failOnExtensionGate());
        return report;
    }

    public Map<String, Object> extensionAvailabilityContractReport(ExtensionAvailabilityContractReport contract) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("passed", contract.passed());
        report.put("failed", contract.failed());
        report.put("status", contract.status());
        report.put("violationCount", contract.violationCount());
        report.put("summaries", contract.summaries());
        report.put("byExtensionId", contract.byExtensionId().entrySet().stream()
                .collect(LinkedHashMap::new,
                        (map, entry) -> map.put(entry.getKey(), entry.getValue().stream()
                                .map(this::extensionAvailabilityContractViolationReport)
                                .toList()),
                        LinkedHashMap::putAll));
        return report;
    }

    public Map<String, Object> extensionAvailabilityContractViolationReport(
            ExtensionAvailabilityContractViolation violation) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("extensionId", violation.extensionId());
        report.put("code", violation.code());
        report.put("message", violation.message());
        report.put("summary", violation.summary());
        return report;
    }

    public Map<String, Object> extensionAvailabilityPolicyReport(ExtensionAvailabilityPolicy.Result result) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("configured", result.configured());
        report.put("passed", result.passed());
        report.put("status", result.status());
        report.put("violations", result.violations());
        report.put("requiredExtensions", result.requiredExtensions());
        report.put("requiredProductionExtensions", result.requiredProductionExtensions());
        report.put("forbiddenExtensions", result.forbiddenExtensions());
        report.put("configuration", extensionAvailabilityPolicyConfigurationReport());
        return report;
    }

    public Map<String, Object> extensionAvailabilityPolicyConfigurationReport() {
        Map<String, Object> configuration = new LinkedHashMap<>();
        configuration.put("requiredExtensions", extensionAvailabilityPolicyConfigurationEntry(
                ExtensionAvailabilityPolicy.REQUIRED_PROPERTY,
                ExtensionAvailabilityPolicy.REQUIRED_ENV));
        configuration.put("requiredProductionExtensions", extensionAvailabilityPolicyConfigurationEntry(
                ExtensionAvailabilityPolicy.REQUIRED_PRODUCTION_PROPERTY,
                ExtensionAvailabilityPolicy.REQUIRED_PRODUCTION_ENV));
        configuration.put("forbiddenExtensions", extensionAvailabilityPolicyConfigurationEntry(
                ExtensionAvailabilityPolicy.FORBIDDEN_PROPERTY,
                ExtensionAvailabilityPolicy.FORBIDDEN_ENV));
        return configuration;
    }

    public Map<String, Object> extensionAvailabilityPolicyConfigurationEntry(
            String propertyName,
            String environmentName) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("propertyName", propertyName);
        entry.put("environmentName", environmentName);
        entry.put("source", extensionAvailabilityPolicyConfigurationSource(propertyName, environmentName));
        return entry;
    }

    public String extensionAvailabilityPolicyConfigurationSource(String propertyName, String environmentName) {
        if (inspection.hasText(System.getProperty(propertyName))) {
            return "system_property";
        }
        if (inspection.hasText(System.getenv(environmentName))) {
            return "environment";
        }
        return "unset";
    }

    public Map<String, Object> extensionAvailabilityTotals(List<ExtensionAvailability> extensions) {
        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("extensions", extensions.size());
        totals.put("attached", countExtensionAvailability(extensions, ExtensionAvailability::attached));
        totals.put("detached", countExtensionAvailability(extensions, ExtensionAvailability::detached));
        totals.put("healthy", countExtensionAvailability(extensions, ExtensionAvailability::healthy));
        totals.put("unhealthy", countExtensionAvailability(extensions, availability -> !availability.healthy()));
        totals.put("productionReady", countExtensionAvailability(extensions, ExtensionAvailability::productionReady));
        totals.put("notProductionReady",
                countExtensionAvailability(extensions, availability -> !availability.productionReady()));
        totals.put("byStatus", extensionAvailabilityStatusTotals(extensions));
        totals.put("byKind", extensionAvailabilityKindTotals(extensions));
        return totals;
    }

    public Map<String, Long> extensionAvailabilityStatusTotals(List<ExtensionAvailability> extensions) {
        Map<String, Long> totals = new LinkedHashMap<>();
        extensions.stream()
                .map(ExtensionAvailability::status)
                .sorted()
                .forEach(status -> totals.merge(status, 1L, Long::sum));
        return totals;
    }

    public Map<String, Long> extensionAvailabilityKindTotals(List<ExtensionAvailability> extensions) {
        Map<String, Long> totals = new LinkedHashMap<>();
        extensions.stream()
                .map(ExtensionAvailability::kind)
                .sorted()
                .forEach(kind -> totals.merge(kind, 1L, Long::sum));
        return totals;
    }

    public long countExtensionAvailability(
            List<ExtensionAvailability> extensions,
            Predicate<ExtensionAvailability> test) {
        return extensions.stream().filter(test).count();
    }

    public Map<String, Object> audioExtensionSectionReport(ExtensionAvailabilityRegistry registry) {
        PluginAvailabilityChecker.AudioExtensionAvailability suling = PluginAvailabilityChecker.AudioExtensionAvailability
                .fromExtensionAvailability(
                        registry.availability(SulingAudioExtensionAvailabilityProvider.ID)
                                .orElseGet(() -> new SulingAudioExtensionAvailabilityProvider().availability()));

        Map<String, Object> section = new LinkedHashMap<>();
        section.put("suling", audioExtensionAvailabilityReport(suling));
        return section;
    }

    public Map<String, Object> audioExtensionAvailabilityReport(
            PluginAvailabilityChecker.AudioExtensionAvailability availability) {
        Map<String, Object> report = extensionAvailabilityReport(availability.extensionAvailability());
        report.put("flacAvailable", availability.flacAvailable());
        report.put("flacVersion", availability.flacVersion());
        report.put("mp3EncodingAvailable", availability.mp3EncodingAvailable());
        return report;
    }

    public Map<String, Object> extensionAvailabilityReport(ExtensionAvailability availability) {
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

}
