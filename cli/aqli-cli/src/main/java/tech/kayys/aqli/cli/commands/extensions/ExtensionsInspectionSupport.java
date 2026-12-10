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
 * Collects extension registries, plugin doctor snapshots, gates, and runtime diagnostics.
 */
public final class ExtensionsInspectionSupport {

    private final ExtensionsContext ctx;

    public ExtensionsInspectionSupport(ExtensionsContext ctx) {
        this.ctx = ctx;
    }

    public Map<String, RunnerPlugin> collectRunnerPlugins() {
        Map<String, RunnerPlugin> plugins = new LinkedHashMap<>();
        if (ctx.runnerPluginInstances() != null && !ctx.runnerPluginInstances().isUnsatisfied()) {
            for (RunnerPlugin plugin : ctx.runnerPluginInstances()) {
                plugins.putIfAbsent(plugin.id(), plugin);
            }
        }
        for (RunnerPlugin plugin : RunnerPluginManager.getInstance().getAvailablePlugins()) {
            plugins.putIfAbsent(plugin.id(), plugin);
        }
        return plugins;
    }


    public String issueText(Map<?, ?> issue, String key, String fallback) {
        Object value = issue.get(key);
        return value == null ? fallback : String.valueOf(value);
    }

    public List<String> issueStringList(Map<?, ?> issue, String key) {
        Object value = issue.get(key);
        if (!(value instanceof List<?> rawValues)) {
            return List.of();
        }
        return rawValues.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .toList();
    }

    public String problemCodeSummary(Map<String, Long> problemCodeCounts) {
        StringBuilder summary = new StringBuilder();
        for (Map.Entry<String, Long> entry : problemCodeCounts.entrySet()) {
            if (summary.length() > 0) {
                summary.append(", ");
            }
            summary.append(entry.getKey()).append("=").append(entry.getValue());
        }
        return summary.toString();
    }


    public ModelFamilyPluginRegistry collectModelFamilyPluginRegistry(ClassLoader pluginClassLoader) {
        ModelFamilyPluginRegistry packagedRegistry = ModelFamilyPluginRegistry.global();
        if (ctx.modelFamilyPluginInstances() != null && !ctx.modelFamilyPluginInstances().isUnsatisfied()) {
            for (ModelFamilyPlugin plugin : ctx.modelFamilyPluginInstances()) {
                packagedRegistry.register(plugin);
            }
        }
        return packagedRegistry;
    }

    public UnifiedRuntimeRegistry collectUnifiedRuntimeRegistry(ClassLoader pluginClassLoader) {
        return UnifiedRuntimeRegistry.discover(pluginClassLoader);
    }

    public Map<String, ModelFamilyPlugin> collectModelFamilyPlugins(ModelFamilyPluginRegistry registry) {
        Map<String, ModelFamilyPlugin> families = new LinkedHashMap<>();
        for (ModelFamilyPlugin plugin : registry.all()) {
            families.putIfAbsent(plugin.descriptor().id(), plugin);
        }
        return families;
    }

    public ExtensionAvailabilityRegistry extensionAvailabilityRegistry(ClassLoader pluginClassLoader) {
        return PluginAvailabilityChecker.getExtensionAvailabilityRegistry(pluginClassLoader);
    }

    public static String normalizeModelFamilyId(String familyId) {
        if (familyId == null) {
            return "";
        }
        return familyId.startsWith("model-family/")
                ? familyId.substring("model-family/".length())
                : familyId;
    }

    public static ModelFamilyPlugin modelFamilyPluginById(
            Map<String, ModelFamilyPlugin> families,
            String normalizedFamilyId) {
        ModelFamilyPlugin plugin = families.get(normalizedFamilyId);
        return plugin == null ? families.get("model-family/" + normalizedFamilyId) : plugin;
    }

    public static String shortText(String value, int maxLength) {
        if (value == null || value.isBlank() || value.length() <= maxLength) {
            return value == null || value.isBlank() ? "-" : value;
        }
        return value.substring(0, Math.max(0, maxLength - 3)) + "...";
    }

    public static String shortProblemCounts(Map<String, Integer> problemCounts) {
        if (problemCounts == null || problemCounts.isEmpty()) {
            return "none";
        }
        return problemCounts.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .reduce((left, right) -> left + ", " + right)
                .orElse("none");
    }

    public static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }


    public PluginDoctorSnapshot pluginDoctorSnapshot(ExternalPluginClasspathScope pluginScope) {
        ModelFamilyPluginRegistry modelFamilyRegistry = collectModelFamilyPluginRegistry(
                pluginScope.discoveryClassLoader());
        Map<String, ModelFamilyPlugin> modelFamilies = collectModelFamilyPlugins(modelFamilyRegistry);
        ExtensionAvailabilityRegistry extensionRegistry = extensionAvailabilityRegistry(
                pluginScope.discoveryClassLoader());
        UnifiedRuntimeRegistry unifiedRuntimeRegistry = collectUnifiedRuntimeRegistry(
                pluginScope.discoveryClassLoader());
        return pluginDoctorSnapshot(
                ModelFamilyBundleManifest.load(),
                modelFamilies,
                modelFamilyRegistry,
                extensionRegistry,
                unifiedRuntimeRegistry,
                ExternalPluginClasspath.inspectPluginDirectories(ctx.externalPluginDirectories()));
    }

    public PluginDoctorSnapshot pluginDoctorSnapshot(
            ModelFamilyBundleManifest manifest,
            Map<String, ModelFamilyPlugin> modelFamilies,
            ModelFamilyPluginRegistry modelFamilyRegistry,
            ExtensionAvailabilityRegistry extensionRegistry,
            UnifiedRuntimeRegistry unifiedRuntimeRegistry,
            ExternalPluginClasspath.PluginDirectoryInspection pluginDirectoryInspection) {
        List<ExtensionAvailability> extensions = extensionRegistry.availabilityReports();
        ExtensionAvailabilityGate extensionGate = extensionAvailabilityGate(extensionRegistry);
        ModelFamilyBundleGate modelFamilyGate = PluginAvailabilityChecker.modelFamilyBundleGate(
                manifest,
                modelFamilies.keySet(),
                modelFamilyRegistry);
        List<UnifiedRuntimeRequirementCompatibility> unifiedRuntimeRequirements = UnifiedRuntimeRequirementResolver
                .evaluate(
                        modelFamilyRegistry,
                        unifiedRuntimeRegistry,
                        manifest.families());
        PluginGates gates = applyRunnerRouteContractGate(PluginGates.withUnifiedRuntimeRequirements(
                PluginGates.withUnifiedRuntimeReadiness(
                        PluginGates.withPluginDirectoryReadiness(
                                PluginGates.evaluate(extensionGate, modelFamilyGate),
                                pluginDirectoryInspection),
                        unifiedRuntimeRegistry),
                unifiedRuntimeRequirements));
        return new PluginDoctorSnapshot(
                manifest,
                modelFamilyRegistry,
                modelFamilies,
                extensionRegistry,
                extensions,
                extensionGate,
                modelFamilyGate,
                gates,
                PluginAvailabilityChecker.modelFamilyBundleAvailability(manifest, modelFamilies.keySet()),
                modelFamilyRegistry.directSafetensorCompatibilitySummaryForFamilies(manifest.families()),
                routeBenchmarkCacheReadinessReport(),
                unifiedRuntimeRegistry,
                unifiedRuntimeRequirements,
                pluginDirectoryInspection);
    }

    public String pluginDoctorSummary(ExternalPluginClasspathScope pluginScope, PluginDoctorSnapshot snapshot) {
        String scope = pluginScope.active() ? "External plugin classpath" : "Packaged plugin registry";
        if (snapshot.pluginGates().passed()) {
            return scope + " passed configured plugin gates.";
        }
        return scope + " failed configured plugin gates: " + snapshot.pluginGates().status() + ".";
    }

    public List<String> pluginDoctorRecommendations(
            ExternalPluginClasspathScope pluginScope,
            PluginDoctorSnapshot snapshot) {
        List<String> recommendations = new ArrayList<>();
        ExternalPluginClasspath.PluginDirectoryReport directories = ExternalPluginClasspath
                .pluginDirectoryReport(ctx.externalPluginDirectories());
        if (!pluginScope.active()) {
            recommendations.add(
                    "No external plugin classpath is attached; this doctor run only validates packaged/global plugins.");
        }
        if (directories.defaultDirectoryExists() && !directories.defaultDirectoryActive()) {
            recommendations.add("Load the default plugin directory with --plugin-dir "
                    + directories.defaultDirectory()
                    + " or set AQLI_PLUGIN_AUTOLOAD_DEFAULT_DIR=true.");
        }
        ExternalPluginClasspath.PluginDirectoryInspection pluginDirectoryInspection = snapshot
                .pluginDirectoryInspection();
        boolean tokenizerMetadataNeedsAttention = pluginDirectoryInspection.pluginTokenizerMetadataPending() > 0
                || pluginDirectoryInspection.pluginTokenizerMetadataMissing() > 0
                || pluginDirectoryInspection.pluginTokenizerMetadataInvalid() > 0;
        boolean unifiedRuntimeNeedsAttention = !snapshot.unifiedRuntimeRegistry().modelTypeConflicts().isEmpty()
                || snapshot.unifiedRuntimeRegistry().reports().stream()
                        .anyMatch(report -> !report.valid());
        if (snapshot.pluginGates().passed() && !tokenizerMetadataNeedsAttention && !unifiedRuntimeNeedsAttention) {
            recommendations.add("Configured plugin gates pass for this scope.");
        }
        if (snapshot.extensionGate().failed()) {
            recommendations.add(
                    "Fix extension policy/provider contract violations before enabling fail-on-extension-gate in CI.");
        }
        if (!snapshot.bundleAvailability().productionSafetyPassed()) {
            String pendingFamilies = snapshot.bundleAvailability().productionPendingTokenizerFamilies().isEmpty()
                    ? "the pending tokenizer families"
                    : String.join(", ", snapshot.bundleAvailability().productionPendingTokenizerFamilies());
            recommendations.add("Keep " + pendingFamilies + " out of prod_* model-family bundle presets, "
                    + "or finish their tokenizer adapter metadata before production inference.");
        }
        if ("failed".equals(snapshot.bundleAvailability().catalogReadinessStatus())) {
            Set<String> readinessPending = new LinkedHashSet<>();
            readinessPending.addAll(snapshot.bundleAvailability().productionReadinessPendingFamilies());
            readinessPending.addAll(snapshot.bundleAvailability().directSafetensorPendingFamilies());
            String pendingFamilies = readinessPending.isEmpty()
                    ? "the production/direct readiness blockers"
                    : String.join(", ", readinessPending);
            recommendations.add("Fix " + pendingFamilies + " with :cli:aqli-cli:validateModelFamilyModuleCatalog "
                    + "before packaging this model-family bundle for production inference.");
        }
        if (snapshot.modelFamilyGate().failed()) {
            recommendations
                    .add("Fix model-family availability/contracts or adjust the selected production bundle preset.");
        }
        if (pluginDirectoryInspection.pluginInstallNotReady() > 0) {
            recommendations.add("Repair or detach not-ready model-family plugin jars in plugin directories before "
                    + "enabling --fail-on-plugin-gates in CI.");
        }
        if (pluginDirectoryInspection.pluginTokenizerMetadataMissing() > 0) {
            recommendations
                    .add("Add plugin.json properties.tokenizerKind or tokenizerKinds to model-family plugin jars "
                            + "so tokenizer routing is explicit for production bundles.");
        }
        if (pluginDirectoryInspection.pluginTokenizerMetadataPending() > 0) {
            recommendations.add("Keep pending-tokenizer model-family plugin jars out of production presets until their "
                    + "tokenizer adapter is implemented, or clear tokenizerMetadataStatus=pending once ready.");
        }
        if (pluginDirectoryInspection.pluginTokenizerMetadataInvalid() > 0) {
            recommendations.add("Use supported plugin.json tokenizer kinds for model-family plugin jars: "
                    + ExternalPluginClasspath.SUPPORTED_TOKENIZER_KINDS_DESCRIPTION + ".");
        }
        if (!pluginDirectoryInspection.errors().isEmpty()) {
            recommendations.add("Fix plugin directory inspection errors before relying on external plugin autoload.");
        }
        if (!snapshot.unifiedRuntimeRegistry().modelTypeConflicts().isEmpty()) {
            recommendations.add("Detach duplicate unified runtime plugins, or split their model_type claims so each "
                    + "unified model type has a single runtime owner.");
        }
        if (snapshot.unifiedRuntimeRegistry().reports().stream().anyMatch(report -> !report.valid())) {
            recommendations
                    .add("Fix unified runtime manifest violations before relying on the runtime for model-family "
                            + "availability or production inference.");
        }
        List<String> routeBenchmarkProblems = stringList(snapshot.routeBenchmarkCache().get("problems"));
        if (routeBenchmarkProblems.contains("cache_disabled")) {
            recommendations.add(
                    "Enable the route benchmark cache before using benchmark-cache route profiles in production readiness checks.");
        }
        if (routeBenchmarkProblems.contains("cache_unreadable")
                || routeBenchmarkProblems.contains("cache_directory_unwritable")) {
            recommendations.add("Fix route benchmark cache filesystem permissions or set "
                    + "-Daqli.cli.route_benchmark_cache_dir to a writable deployment cache directory.");
        }
        if (routeBenchmarkProblems.contains("invalid_cache_lines")
                || routeBenchmarkProblems.contains("stale_entries_ignored_for_route_profiles")) {
            recommendations
                    .add("Refresh or prune route benchmark measurements with aqli route-benchmarks doctor --strict "
                            + "and aqli route-benchmarks prune --dry-run before comparing runner performance.");
        }
        if (routeBenchmarkProblems.contains("no_trusted_route_profiles")) {
            recommendations
                    .add("Run a fresh local generation for each production provider/format route before relying on "
                            + "benchmark-cache route profile advice.");
        }
        recommendations.addAll(UnifiedRuntimeRequirementRecommendations.fromTotals(
                UnifiedRuntimeRequirementReports.totals(snapshot.unifiedRuntimeRequirementCompatibility())));

        List<String> missingFamilies = snapshot.manifest().missingDiscovered(snapshot.modelFamilies().keySet());
        if (!missingFamilies.isEmpty()) {
            recommendations.add("Attach model-family plugins with --plugin-dir, --plugin-classpath, or "
                    + "AQLI_PLUGIN_DIRS for: " + String.join(", ", missingFamilies) + ".");
        }

        ModelFamilyRuntimeCompatibilitySummary directSummary = snapshot.directSafetensorSummary();
        List<String> blockedFamilyIds = snapshot.manifest().families().stream()
                .filter(id -> !directSummary.compatibleFamilyIds().contains(id))
                .toList();
        if (snapshot.manifest().requiresDirectSafetensorRuntime() && !blockedFamilyIds.isEmpty()) {
            recommendations.add("Add direct SafeTensor adapters/tokenizers for: "
                    + String.join(", ", blockedFamilyIds) + ".");
        }
        if (recommendations.isEmpty()) {
            recommendations.add("No immediate plugin action is required for this scope.");
        }
        return recommendations;
    }


    public static List<String> stringList(Object value) {
        if (value instanceof List<?> values) {
            return values.stream()
                    .map(String::valueOf)
                    .toList();
        }
        return List.of();
    }

    public long selectedDiscoveredFamilyCount(PluginDoctorSnapshot snapshot) {
        return snapshot.manifest().families().stream()
                .filter(snapshot.modelFamilies()::containsKey)
                .count();
    }

    public static List<String> extensionIds(List<ExtensionAvailability> extensions) {
        return extensions.stream()
                .map(ExtensionAvailability::id)
                .filter(ExtensionsInspectionSupport::hasText)
                .sorted()
                .toList();
    }

    public static String joinedLimited(List<String> values, int limit) {
        if (values == null || values.isEmpty()) {
            return "none";
        }
        int safeLimit = Math.max(1, limit);
        if (values.size() <= safeLimit) {
            return String.join(", ", values);
        }
        return String.join(", ", values.subList(0, safeLimit))
                + ", +" + (values.size() - safeLimit) + " more";
    }

    public static String displayPathsOrNone(List<Path> paths) {
        List<String> display = ExternalPluginClasspath.display(paths);
        return display.isEmpty() ? "none" : String.join(", ", display);
    }


    public PluginGates currentPluginGates(ExternalPluginClasspathScope pluginScope) {
        ModelFamilyPluginRegistry modelFamilyRegistry = collectModelFamilyPluginRegistry(
                pluginScope.discoveryClassLoader());
        ModelFamilyBundleManifest manifest = ModelFamilyBundleManifest.load();
        Map<String, ModelFamilyPlugin> families = collectModelFamilyPlugins(modelFamilyRegistry);
        return currentPluginGates(
                extensionAvailabilityRegistry(pluginScope.discoveryClassLoader()),
                manifest,
                families.keySet(),
                modelFamilyRegistry,
                collectUnifiedRuntimeRegistry(pluginScope.discoveryClassLoader()),
                ExternalPluginClasspath.inspectPluginDirectories(ctx.externalPluginDirectories()));
    }

    public PluginGates currentPluginGates(
            ExtensionAvailabilityRegistry extensionRegistry,
            ModelFamilyBundleManifest manifest,
            Set<String> discoveredFamilyIds,
            ModelFamilyPluginRegistry modelFamilyRegistry,
            UnifiedRuntimeRegistry unifiedRuntimeRegistry,
            ExternalPluginClasspath.PluginDirectoryInspection pluginDirectoryInspection) {
        List<UnifiedRuntimeRequirementCompatibility> unifiedRuntimeRequirements = UnifiedRuntimeRequirementResolver
                .evaluate(
                        modelFamilyRegistry,
                        unifiedRuntimeRegistry,
                        manifest.families());
        return applyRunnerRouteContractGate(PluginGates.withUnifiedRuntimeRequirements(
                PluginGates.withUnifiedRuntimeReadiness(
                        PluginGates.withPluginDirectoryReadiness(PluginGates.evaluate(
                                extensionAvailabilityGate(extensionRegistry),
                                PluginAvailabilityChecker.modelFamilyBundleGate(
                                        manifest,
                                        discoveredFamilyIds,
                                        modelFamilyRegistry)),
                                pluginDirectoryInspection),
                        unifiedRuntimeRegistry),
                unifiedRuntimeRequirements));
    }

    public PluginGates applyRunnerRouteContractGate(PluginGates gates) {
        return RouteBenchmarkCacheReportContract.applyGate(
                RunnerRouteContractBundle.applyGate(gates, RunnerRouteContractBundle.report()),
                routeBenchmarkCacheReadinessReport());
    }

    public Map<String, Object> routeBenchmarkCacheReadinessReport() {
        Map<String, Object> report = new LinkedHashMap<>(RouteBenchmarkCacheReports.summaryReport(5));
        report.put("failOnRouteBenchmarkCache", ctx.failOnRouteBenchmarkCache());
        return report;
    }

    public ExtensionAvailabilityGate extensionAvailabilityGate(ExtensionAvailabilityRegistry registry) {
        List<ExtensionAvailability> extensions = registry.availabilityReports();
        ExtensionAvailabilityPolicy.Result policy = ExtensionAvailabilityPolicy.fromRuntimeConfiguration()
                .evaluate(extensions);
        return ExtensionAvailabilityGate.evaluate(policy, registry.contractReport());
    }


    public Set<String> getRuntimeProviderIds() {
        return new LinkedHashSet<>();
    }

    public boolean isClassPresent(String className) {
        try {
            Class.forName(className, false, Thread.currentThread().getContextClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

}
