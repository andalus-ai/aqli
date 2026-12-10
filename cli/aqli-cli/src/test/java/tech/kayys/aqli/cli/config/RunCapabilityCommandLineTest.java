package tech.kayys.aqli.cli.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import io.quarkus.test.junit.QuarkusTest;
import picocli.CommandLine;
import picocli.CommandLine.Model.OptionSpec;

@QuarkusTest
class RunCapabilityCommandLineTest {

    @Inject
    CommandLine commandLine;

    @Inject
    RunCapabilityParseResultObserver observer;

    @Test
    void registersServiceLoadedCapabilityOptionsBeforeArgumentParsing() {
        CommandLine runCommand = commandLine.getSubcommands().get("run");
        assertNotNull(runCommand, "run command must remain part of the Quarkus command tree");
<<<<<<< HEAD
        assertNotNull(
                runCommand.getSubcommands().get("registry-probe"),
                "ServiceLoader capability subcommand must be present in the command model");
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732

        OptionSpec option = runCommand.getCommandSpec().findOption("--registry-probe");
        assertNotNull(option, "ServiceLoader capability option must be present in the command model");

        CommandLine.ParseResult parsed = commandLine.parseArgs("run", "--registry-probe");
        assertNotNull(parsed.subcommand());
        assertTrue(parsed.subcommand().hasMatchedOption("--registry-probe"));
<<<<<<< HEAD
        CommandLine.ParseResult nestedParsed = commandLine.parseArgs("run", "registry-probe");
        assertEquals("registry-probe",
                nestedParsed.subcommand().subcommand().commandSpec().name());
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732

        RegistryProbeRunCapabilityProvider.VALIDATION_COUNT.set(0);
        observer.validateRunCapabilities(parsed);
        assertEquals(1, RegistryProbeRunCapabilityProvider.VALIDATION_COUNT.get(),
                "the parsed run invocation must be validated by discovered capabilities");
    }
}
