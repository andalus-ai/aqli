package tech.kayys.aqli.cli.spi.run;

import java.util.Objects;

/**
 * A Picocli command contributed beneath {@code aqli run}.
 *
 * @param name command name exposed under {@code aqli run}
 * @param commandType Picocli command type instantiated by the active command factory
 */
public record RunCapabilitySubcommand(String name, Class<?> commandType) {

    public RunCapabilitySubcommand {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(commandType, "commandType");
        if (name.isBlank() || !name.equals(name.trim())) {
            throw new IllegalArgumentException("Run capability subcommand name must be non-blank and trimmed");
        }
    }
}
