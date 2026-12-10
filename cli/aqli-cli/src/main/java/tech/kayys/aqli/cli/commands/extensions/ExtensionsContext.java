package tech.kayys.aqli.cli.commands.extensions;

import jakarta.enterprise.inject.Instance;
import tech.kayys.aljabr.spi.model.ModelFamilyPlugin;
import tech.kayys.aqli.plugin.runner.RunnerPlugin;
import tech.kayys.aqli.sdk.core.AqliSdk;

import java.util.List;

/**
 * Runtime dependencies and CLI options needed by extension inspection, reporting, and printing.
 */
public record ExtensionsContext(
        AqliSdk sdk,
        Instance<RunnerPlugin> runnerPluginInstances,
        Instance<ModelFamilyPlugin> modelFamilyPluginInstances,
        boolean showAll,
        List<String> externalPluginClasspath,
        List<String> externalPluginDirectories,
        boolean failOnExtensionGate,
        boolean failOnModelFamilyGate,
        boolean failOnPluginGates,
        boolean failOnRouteBenchmarkCache) {
}
