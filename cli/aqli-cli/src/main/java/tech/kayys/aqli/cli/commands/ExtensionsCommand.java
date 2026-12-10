package tech.kayys.aqli.cli.commands;

import io.quarkus.arc.Unremovable;
import jakarta.enterprise.context.Dependent;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import tech.kayys.aljabr.spi.model.ModelFamilyPlugin;
import tech.kayys.aljabr.spi.model.ModelFamilyPluginRegistry;
import tech.kayys.aqli.cli.commands.extensions.ExtensionsConsolePrinter;
import tech.kayys.aqli.cli.commands.extensions.ExtensionsContext;
import tech.kayys.aqli.cli.commands.extensions.ExtensionsInspectionSupport;
import tech.kayys.aqli.cli.commands.extensions.ExtensionsJsonReportBuilder;
import tech.kayys.aqli.cli.util.ExtensionAvailabilityGate;
import tech.kayys.aqli.cli.util.ExternalPluginClasspath;
import tech.kayys.aqli.cli.util.ExternalPluginClasspathScope;
import tech.kayys.aqli.cli.util.ModelFamilyBundleGate;
import tech.kayys.aqli.cli.util.ModelFamilyBundleManifest;
import tech.kayys.aqli.cli.util.PluginAvailabilityChecker;
import tech.kayys.aqli.cli.util.PluginGates;
import tech.kayys.aqli.plugin.runner.RunnerPlugin;
import tech.kayys.aqli.sdk.core.AqliSdk;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Show built-in modules, runner plugins, and kernel platform info.
 * Provides a complete view of the multilevel plugin system.
 */
@Dependent
@Unremovable
@Command(name = "modules", aliases = { "components",
        "runtime-extensions" }, description = "Show packaged runtime modules, built-in plugins, and kernel info")
public class ExtensionsCommand implements Runnable {

    @Inject
    AqliSdk sdk;

    @Inject
    Instance<RunnerPlugin> runnerPluginInstances;

    @Inject
    Instance<ModelFamilyPlugin> modelFamilyPluginInstances;

    @Option(names = { "-a", "--all" }, description = "Show missing runtime modules too")
    boolean showAll;

    @Option(names = { "--json" }, description = "Print a machine-readable module report")
    boolean jsonOutput;

    @Option(names = { "--doctor",
            "--plugin-doctor" }, description = "Print a focused detachable plugin validation report")
    boolean pluginDoctor;

    @Option(names = {
            ExternalPluginClasspath.OPTION_PLUGIN_CLASSPATH,
            ExternalPluginClasspath.OPTION_EXTERNAL_PLUGIN_CLASSPATH }, split = ",", description = ExternalPluginClasspath.MODEL_FAMILY_AND_EXTENSION_OPTION_DESCRIPTION)
    List<String> externalPluginClasspath = new ArrayList<>();

    @Option(names = {
            ExternalPluginClasspath.OPTION_PLUGIN_DIR,
            ExternalPluginClasspath.OPTION_EXTERNAL_PLUGIN_DIR }, split = ",", description = ExternalPluginClasspath.PLUGIN_DIRECTORY_OPTION_DESCRIPTION)
    List<String> externalPluginDirectories = new ArrayList<>();

    @Option(names = {
            "--fail-on-extension-gate" }, description = "Fail after printing the report when extension policy or provider contracts fail")
    boolean failOnExtensionGate;

    @Option(names = {
            "--fail-on-model-family-gate" }, description = "Fail after printing the report when model-family bundle availability or contracts fail")
    boolean failOnModelFamilyGate;

    @Option(names = {
            "--fail-on-plugin-gates" }, description = "Fail after printing the report when any plugin release gate fails")
    boolean failOnPluginGates;

    @Option(names = {
            "--fail-on-route-benchmark-cache" }, description = "Fail after printing the report when route benchmark cache readiness has problems")
    boolean failOnRouteBenchmarkCache;

    @Override
    public void run() {
        try (ExternalPluginClasspathScope pluginScope = pluginClasspathScope()) {
            run(pluginScope);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to close external plugin classpath", e);
        }
    }

    private void run(ExternalPluginClasspathScope pluginScope) {
        ExtensionsContext ctx = new ExtensionsContext(
                sdk,
                runnerPluginInstances,
                modelFamilyPluginInstances,
                showAll,
                externalPluginClasspath,
                externalPluginDirectories,
                failOnExtensionGate,
                failOnModelFamilyGate,
                failOnPluginGates,
                failOnRouteBenchmarkCache);
        ExtensionsInspectionSupport inspection = new ExtensionsInspectionSupport(ctx);
        ExtensionsJsonReportBuilder reports = new ExtensionsJsonReportBuilder(ctx, inspection);
        ExtensionsConsolePrinter printer = new ExtensionsConsolePrinter(ctx, inspection, reports);

        if (jsonOutput) {
            if (pluginDoctor) {
                printer.printJson(reports.buildPluginDoctorReport(pluginScope), "plugin doctor JSON report");
            } else {
                printer.printJsonReport(pluginScope);
            }
            enforceGates(pluginScope, inspection);
            return;
        }

        if (pluginDoctor) {
            printer.printPluginDoctor(pluginScope);
            enforceGates(pluginScope, inspection);
            return;
        }

        // === Section 1: Kernel Platform ===
        printer.printKernelInfo();
        System.out.println();

        // === Section 2: Runtime Modules ===
        printer.printExtensions();
        System.out.println();

        // === Section 3: Runner Plugins ===
        printer.printRunnerPlugins();
        System.out.println();

        // === Section 4: Model Families ===
        printer.printModelFamilies(pluginScope);
        System.out.println();

        // === Section 5: Unified Multimodal Runtimes ===
        printer.printUnifiedRuntimes(pluginScope);
        System.out.println();

        // === Section 6: Extension Availability ===
        printer.printExtensionAvailability(pluginScope);
        System.out.println();

        // === Section 7: Plugin Gates ===
        printer.printPluginGates(pluginScope);
        System.out.println();

        // === Section 8: Dynamic Plugins ===
        printer.printDynamicPlugins();
        enforceGates(pluginScope, inspection);
    }

    private void enforceGates(ExternalPluginClasspathScope pluginScope, ExtensionsInspectionSupport inspection) {
        enforcePluginGatesIfRequested(pluginScope, inspection);
        enforceExtensionGateIfRequested(pluginScope, inspection);
        enforceModelFamilyGateIfRequested(pluginScope, inspection);
        enforceRouteBenchmarkCacheIfRequested(inspection);
    }

    private ExternalPluginClasspathScope pluginClasspathScope() {
        return ExternalPluginClasspathScope.open(
                externalPluginClasspath,
                externalPluginDirectories,
                ExtensionsCommand.class);
    }

    private void enforcePluginGatesIfRequested(
            ExternalPluginClasspathScope pluginScope,
            ExtensionsInspectionSupport inspection) {
        if (!failOnPluginGates) {
            return;
        }
        PluginGates gates = inspection.currentPluginGates(pluginScope);
        if (gates.failed()) {
            throw new IllegalStateException(gates.failureMessage());
        }
    }

    private void enforceExtensionGateIfRequested(
            ExternalPluginClasspathScope pluginScope,
            ExtensionsInspectionSupport inspection) {
        if (!failOnExtensionGate) {
            return;
        }
        ExtensionAvailabilityGate gate = inspection.extensionAvailabilityGate(
                inspection.extensionAvailabilityRegistry(pluginScope.discoveryClassLoader()));
        if (gate.failed()) {
            throw new IllegalStateException(gate.failureMessage());
        }
    }

    private void enforceModelFamilyGateIfRequested(
            ExternalPluginClasspathScope pluginScope,
            ExtensionsInspectionSupport inspection) {
        if (!failOnModelFamilyGate) {
            return;
        }
        ModelFamilyBundleManifest manifest = ModelFamilyBundleManifest.load();
        ModelFamilyPluginRegistry registry = inspection.collectModelFamilyPluginRegistry(
                pluginScope.discoveryClassLoader());
        Map<String, ModelFamilyPlugin> families = inspection.collectModelFamilyPlugins(registry);
        ModelFamilyBundleGate gate = PluginAvailabilityChecker.modelFamilyBundleGate(
                manifest,
                families.keySet(),
                registry);
        if (gate.failed()) {
            throw new IllegalStateException(gate.failureMessage());
        }
    }

    private void enforceRouteBenchmarkCacheIfRequested(ExtensionsInspectionSupport inspection) {
        if (!failOnRouteBenchmarkCache) {
            return;
        }
        Map<String, Object> report = inspection.routeBenchmarkCacheReadinessReport();
        List<String> problems = ExtensionsInspectionSupport.stringList(report.get("problems"));
        if (!problems.isEmpty()) {
            throw new IllegalStateException("Route benchmark cache failed readiness gate: "
                    + String.join(", ", problems));
        }
    }
}
