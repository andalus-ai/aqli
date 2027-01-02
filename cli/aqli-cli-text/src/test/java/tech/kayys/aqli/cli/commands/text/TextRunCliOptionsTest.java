package tech.kayys.aqli.cli.commands.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.OptionSpec;

/**
 * Verifies the text capability's CLI option contract and typed snapshot.
 */
class TextRunCliOptionsTest {

    @Test
    void preservesTextOptionNamesDefaultsAndSnapshot() {
        TextRunOptions options = snapshot();
        assertEquals(0.2, options.temperature());
        assertEquals(0.9, options.topP());
        assertEquals(40, options.topK());
        assertEquals(1.1, options.repeatPenalty());
        assertFalse(options.jsonMode());
        assertEquals(2048, options.maxTokens());
        assertEquals(0, options.mirostat());
        assertNull(options.grammar());
    }

    @Test
    void parsesTextOptionOverrides() {
        TextRunOptions options = snapshot(
                "--temperature", "0.7",
                "--top-p", "0.8",
                "--top-k", "12",
                "--repeat-penalty", "1.25",
                "--json",
                "--max-tokens", "96",
                "--mirostat", "2",
                "--grammar", "root ::= \"ok\"");

        assertEquals(0.7, options.temperature());
        assertEquals(0.8, options.topP());
        assertEquals(12, options.topK());
        assertEquals(1.25, options.repeatPenalty());
        assertTrue(options.jsonMode());
        assertEquals(96, options.maxTokens());
        assertEquals(2, options.mirostat());
        assertEquals("root ::= \"ok\"", options.grammar());
    }

    private static TextRunOptions snapshot(String... args) {
        CommandLine commandLine = new CommandLine(new TestCommand());
        TextRunCapability capability = new TextRunCapability();
        capability.registerOptions(commandLine.getCommandSpec());
        commandLine.getCommandSpec().addOption(OptionSpec.builder("--json")
                .type(boolean.class)
                .arity("0")
                .build());
        return capability.snapshot(commandLine.parseArgs(args));
    }

    @Command
    private static final class TestCommand {
    }
}
