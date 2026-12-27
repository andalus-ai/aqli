package tech.kayys.aqli.cli.spi.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.ParseResult;

class ServiceLoaderRunCapabilityRegistryTest {

    @Test
    void ordersCapabilitiesDeterministicallyAndFindsById() {
        RunCapability audio = capability("audio");
        RunCapability text = capability("text");
        RunCapabilityRegistry registry = ServiceLoaderRunCapabilityRegistry.fromProviders(List.of(
                provider("text", text),
                provider("audio", audio)));

        assertEquals(List.of("audio", "text"),
                registry.capabilities().stream().map(RunCapability::id).toList());
        assertTrue(registry.find("text").isPresent());
        assertFalse(registry.find("video").isPresent());
    }

    @Test
    void rejectsDuplicateCapabilityIds() {
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> ServiceLoaderRunCapabilityRegistry.fromProviders(List.of(
                        provider("text", capability("text")),
                        provider("text", capability("text")))));
        assertTrue(error.getMessage().contains("Duplicate run capability id"));
    }

    @Test
    void rejectsProviderAndCapabilityIdMismatch() {
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> ServiceLoaderRunCapabilityRegistry.fromProviders(
                        List.of(provider("text", capability("audio")))));
        assertTrue(error.getMessage().contains("does not match"));
    }

    @Test
    void snapshotsTypedCapabilityOptions() {
        class TextCapability implements RunCapability, RunCapabilityOptions<TextOptions> {
            @Override
            public String id() {
                return "text";
            }

            @Override
            public void registerOptions(CommandSpec commandSpec) {
            }

            @Override
            public Class<TextOptions> optionsType() {
                return TextOptions.class;
            }

            @Override
            public TextOptions snapshot(ParseResult parseResult) {
                return new TextOptions(128);
            }
        }

        RunCapabilityRegistry registry = ServiceLoaderRunCapabilityRegistry.fromProviders(
                List.of(provider("text", new TextCapability())));
        ParseResult parseResult = new picocli.CommandLine(CommandSpec.create()).parseArgs();

        assertEquals(new TextOptions(128),
                registry.snapshot("text", parseResult, TextOptions.class).orElseThrow());
        assertEquals(new TextOptions(128),
                registry.requiredSnapshot("text", parseResult, TextOptions.class));
    }

    @Test
    void returnsEmptyWhenCapabilityDoesNotContributeOptions() {
        RunCapabilityRegistry registry = ServiceLoaderRunCapabilityRegistry.fromProviders(
                List.of(provider("text", capability("text"))));
        ParseResult parseResult = new picocli.CommandLine(CommandSpec.create()).parseArgs();

        assertTrue(registry.snapshot("text", parseResult, TextOptions.class).isEmpty());
        assertTrue(registry.snapshot("unknown", parseResult, TextOptions.class).isEmpty());
        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> registry.requiredSnapshot("unknown", parseResult, TextOptions.class));
        assertTrue(error.getMessage().contains("unknown"));
        assertTrue(error.getMessage().contains(TextOptions.class.getSimpleName()));
    }

    @Test
    void rejectsMismatchedRequestedOptionsType() {
        class TextCapability implements RunCapability, RunCapabilityOptions<TextOptions> {
            @Override
            public String id() {
                return "text";
            }

            @Override
            public void registerOptions(CommandSpec commandSpec) {
            }

            @Override
            public Class<TextOptions> optionsType() {
                return TextOptions.class;
            }

            @Override
            public TextOptions snapshot(ParseResult parseResult) {
                return new TextOptions(128);
            }
        }

        RunCapabilityRegistry registry = ServiceLoaderRunCapabilityRegistry.fromProviders(
                List.of(provider("text", new TextCapability())));
        ParseResult parseResult = new picocli.CommandLine(CommandSpec.create()).parseArgs();

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> registry.snapshot("text", parseResult, String.class));
        assertTrue(error.getMessage().contains(TextOptions.class.getName()));
    }

    @Test
    void registersCapabilitySubcommandsUsingThePicocliCommandFactory() {
        class TextCapability implements RunCapability {
            @Override
            public String id() {
                return "text";
            }

            @Override
            public void registerOptions(CommandSpec commandSpec) {
            }

            @Override
            public List<RunCapabilitySubcommand> subcommands() {
                return List.of(new RunCapabilitySubcommand("generate", GenerateCommand.class));
            }
        }

        RunCapabilityRegistry registry = ServiceLoaderRunCapabilityRegistry.fromProviders(
                List.of(provider("text", new TextCapability())));
        CommandLine runCommand = new CommandLine(new TestCommand());

        registry.registerSubcommands(runCommand);

        assertTrue(runCommand.getSubcommands().containsKey("generate"));
        assertEquals(GenerateCommand.class, runCommand.getSubcommands().get("generate").getCommand().getClass());
        assertEquals("generate", runCommand.parseArgs("generate").subcommand().commandSpec().name());
    }

    @Test
    void rejectsDuplicateCapabilitySubcommandNames() {
        RunCapability first = commandCapability("audio", "generate");
        RunCapability second = commandCapability("image", "generate");
        RunCapabilityRegistry registry = ServiceLoaderRunCapabilityRegistry.fromProviders(List.of(
                provider("audio", first),
                provider("image", second)));

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> registry.registerSubcommands(new CommandLine(new TestCommand())));

        assertTrue(error.getMessage().contains("Duplicate run subcommand name 'generate'"));
    }

    @Test
    void rejectsNullOptionsSnapshot() {
        class TextCapability implements RunCapability, RunCapabilityOptions<TextOptions> {
            @Override
            public String id() {
                return "text";
            }

            @Override
            public void registerOptions(CommandSpec commandSpec) {
            }

            @Override
            public Class<TextOptions> optionsType() {
                return TextOptions.class;
            }

            @Override
            public TextOptions snapshot(ParseResult parseResult) {
                return null;
            }
        }

        RunCapabilityRegistry registry = ServiceLoaderRunCapabilityRegistry.fromProviders(
                List.of(provider("text", new TextCapability())));
        ParseResult parseResult = new picocli.CommandLine(CommandSpec.create()).parseArgs();

        assertThrows(NullPointerException.class,
                () -> registry.snapshot("text", parseResult, TextOptions.class));
    }

    private record TextOptions(int maxTokens) {
    }

    private static RunCapability commandCapability(String id, String commandName) {
        return new RunCapability() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public void registerOptions(CommandSpec commandSpec) {
            }

            @Override
            public List<RunCapabilitySubcommand> subcommands() {
                return List.of(new RunCapabilitySubcommand(commandName, GenerateCommand.class));
            }
        };
    }

    @Command(name = "generate")
    public static final class GenerateCommand implements Runnable {
        @Override
        public void run() {
        }
    }

    @Command(name = "run")
    public static final class TestCommand implements Runnable {
        @Override
        public void run() {
        }
    }

    private static RunCapabilityProvider provider(String id, RunCapability capability) {
        return new RunCapabilityProvider() {
            @Override
            public String capabilityId() {
                return id;
            }

            @Override
            public RunCapability create() {
                return capability;
            }
        };
    }

    private static RunCapability capability(String id) {
        return new RunCapability() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public void registerOptions(CommandSpec commandSpec) {
            }

            @Override
            public void validate(ParseResult parseResult) {
            }
        };
    }
}
