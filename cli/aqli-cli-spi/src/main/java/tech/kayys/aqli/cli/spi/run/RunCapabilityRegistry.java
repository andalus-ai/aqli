package tech.kayys.aqli.cli.spi.run;

import java.util.Collection;
<<<<<<< HEAD
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import picocli.CommandLine;
=======
import java.util.Optional;

>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.ParseResult;

/**
 * Discovers and coordinates CLI contributions for {@code aqli run}.
 *
 * <p>The registry is a discovery mechanism only. It does not select inference
 * backends, execute requests, or define canonical SDK request semantics.</p>
 */
public interface RunCapabilityRegistry {

    /**
     * Loads providers visible to the supplied class loader.
     */
    static RunCapabilityRegistry load(ClassLoader classLoader) {
        return ServiceLoaderRunCapabilityRegistry.load(classLoader);
    }

    /**
     * Loads providers visible to the thread context class loader.
     */
    static RunCapabilityRegistry load() {
        ClassLoader contextLoader = Thread.currentThread().getContextClassLoader();
        return load(contextLoader != null ? contextLoader : RunCapabilityRegistry.class.getClassLoader());
    }

    Optional<RunCapability> find(String capabilityId);

    /**
     * Returns capabilities in deterministic identifier order.
     */
    Collection<RunCapability> capabilities();

    /**
     * Invokes each capability's option contribution in deterministic order.
     */
    void registerOptions(CommandSpec commandSpec);

    /**
<<<<<<< HEAD
     * Adds each capability's dedicated commands to the supplied {@code run} command.
     */
    default void registerSubcommands(CommandLine runCommand) {
        Objects.requireNonNull(runCommand, "runCommand");
        for (RunCapability capability : capabilities()) {
            List<RunCapabilitySubcommand> subcommands = Objects.requireNonNull(
                    capability.subcommands(),
                    "Run capability '" + capability.id() + "' returned null subcommands");
            for (RunCapabilitySubcommand subcommand : subcommands) {
                Objects.requireNonNull(
                        subcommand,
                        "Run capability '" + capability.id() + "' returned a null subcommand");
                if (runCommand.getSubcommands().containsKey(subcommand.name())) {
                    throw new IllegalStateException("Duplicate run subcommand name '" + subcommand.name()
                            + "' contributed by capability '" + capability.id() + "'");
                }
                Object command;
                try {
                    command = runCommand.getFactory().create(subcommand.commandType());
                } catch (Exception error) {
                    throw new IllegalStateException("Unable to create run subcommand '" + subcommand.name()
                            + "' for capability '" + capability.id() + "'", error);
                }
                if (command == null) {
                    throw new IllegalStateException("Command factory returned null for run subcommand '"
                            + subcommand.name() + "' contributed by capability '" + capability.id() + "'");
                }
                runCommand.addSubcommand(subcommand.name(), command);
            }
        }
    }

    /**
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
     * Validates every discovered capability against the parsed invocation.
     */
    void validate(ParseResult parseResult);

    /**
     * Captures a capability's parsed options as its declared concrete type.
     *
     * <p>Returns empty when the capability is not registered or does not
     * contribute an options snapshot. A requested type that differs from the
     * contributor's declared type is rejected rather than coerced.</p>
     */
    default <T> Optional<T> snapshot(String capabilityId, ParseResult parseResult, Class<T> optionsType) {
        java.util.Objects.requireNonNull(parseResult, "parseResult");
        java.util.Objects.requireNonNull(optionsType, "optionsType");

        RunCapability capability = find(capabilityId).orElse(null);
        if (!(capability instanceof RunCapabilityOptions<?> contributor)) {
            return Optional.empty();
        }

        Class<?> declaredType = java.util.Objects.requireNonNull(
                contributor.optionsType(),
                "Run capability '" + capabilityId + "' returned a null options type");
        if (!declaredType.equals(optionsType)) {
            throw new IllegalArgumentException("Run capability '" + capabilityId
                    + "' contributes options of type " + declaredType.getName()
                    + ", not " + optionsType.getName());
        }

        Object value = java.util.Objects.requireNonNull(
                contributor.snapshot(parseResult),
                "Run capability '" + capabilityId + "' returned a null options snapshot");
        if (!declaredType.isInstance(value)) {
            throw new IllegalStateException("Run capability '" + capabilityId
                    + "' returned an options snapshot that is not an instance of "
                    + declaredType.getName());
        }
        return Optional.of(optionsType.cast(value));
    }
<<<<<<< HEAD

    /**
     * Captures a required capability option snapshot, failing explicitly if the capability
     * is not registered or does not contribute the requested options.
     */
    default <T> T requiredSnapshot(String capabilityId, ParseResult parseResult, Class<T> optionsType) {
        Objects.requireNonNull(capabilityId, "capabilityId");
        Objects.requireNonNull(optionsType, "optionsType");
        return snapshot(capabilityId, parseResult, optionsType)
                .orElseThrow(() -> new IllegalStateException(
                        "Required options from run capability '" + capabilityId
                                + "' are unavailable (expected " + optionsType.getSimpleName() + ")"));
    }
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
}
