package tech.kayys.aqli.cli.config;

<<<<<<< HEAD
import java.util.List;
import picocli.CommandLine.Command;
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Model.OptionSpec;
import picocli.CommandLine.ParseResult;
import java.util.concurrent.atomic.AtomicInteger;
import tech.kayys.aqli.cli.spi.run.RunCapability;
import tech.kayys.aqli.cli.spi.run.RunCapabilityProvider;
<<<<<<< HEAD
import tech.kayys.aqli.cli.spi.run.RunCapabilitySubcommand;
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732

/** Test-only provider proving that Quarkus command construction sees ServiceLoader extensions. */
public class RegistryProbeRunCapabilityProvider implements RunCapabilityProvider {

    static final AtomicInteger VALIDATION_COUNT = new AtomicInteger();

    @Override
    public String capabilityId() {
        return "registry-probe";
    }

    @Override
    public RunCapability create() {
        return new RunCapability() {
            @Override
            public String id() {
                return "registry-probe";
            }

            @Override
            public void registerOptions(CommandSpec commandSpec) {
                commandSpec.addOption(OptionSpec.builder("--registry-probe")
                        .type(boolean.class)
                        .arity("0")
                        .description("Test-only run capability registration probe")
                        .build());
            }

            @Override
<<<<<<< HEAD
            public List<RunCapabilitySubcommand> subcommands() {
                return List.of(new RunCapabilitySubcommand("registry-probe", ProbeCommand.class));
            }

            @Override
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
            public void validate(ParseResult parseResult) {
                VALIDATION_COUNT.incrementAndGet();
            }
        };
    }
<<<<<<< HEAD

    @Command(name = "registry-probe")
    public static final class ProbeCommand implements Runnable {
        @Override
        public void run() {
        }
    }
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
}
