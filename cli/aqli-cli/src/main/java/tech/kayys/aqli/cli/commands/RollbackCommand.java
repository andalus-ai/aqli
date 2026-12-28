package tech.kayys.aqli.cli.commands;

import java.util.concurrent.Callable;

import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

/**
 * Picocli adapter for extension and model-family plugin rollback.
 *
 * <p>Option parsing and command metadata live here. The existing rollback
 * workflow remains delegated to {@link FeaturesCommand} while its filesystem,
 * inspection, and reporting collaborators are progressively extracted.</p>
 */
@Command(name = "rollback", aliases = { "restore" }, mixinStandardHelpOptions = true,
        description = "Restore an installed extension or model-family plugin jar from its latest rollback backup")
public final class RollbackCommand implements Callable<Integer> {
    @Parameters(index = "0", paramLabel = "<target>",
            description = "Jar filename, extension id, feature id, pipeline id, provider class, or removed jar filename")
    String target;

    @Option(names = { "--dir" }, description = "Extension directory to restore into (default: ~/.aqli/extensions)")
    String featureDir;

    @Option(names = { "--plugin-dir" },
            description = "Plugin directory to restore model-family plugin jars into, such as ~/.aqli/plugins")
    String pluginDir;

    @Option(names = { "--backup" }, description = "Specific backup jar filename or path to restore (default: latest)")
    String backup;

    @Option(names = { "--dry-run" }, description = "Print the rollback without restoring the jar")
    boolean dryRun;

    @Option(names = { "--json" }, description = "Print rollback result as JSON")
    boolean json;

    @Override
    public Integer call() {
        FeaturesCommand.Rollback rollback = new FeaturesCommand.Rollback();
        rollback.target = target;
        rollback.featureDir = featureDir;
        rollback.pluginDir = pluginDir;
        rollback.backup = backup;
        rollback.dryRun = dryRun;
        rollback.json = json;
        return rollback.call();
    }
}
