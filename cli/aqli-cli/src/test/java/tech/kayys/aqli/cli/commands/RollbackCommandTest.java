package tech.kayys.aqli.cli.commands;

import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import static org.junit.jupiter.api.Assertions.*;

class RollbackCommandTest {
    @Test
    void preservesCommandNameAliasAndOptions() {
        CommandLine commandLine = new CommandLine(new RollbackCommand());
        assertEquals("rollback", commandLine.getCommandName());
        assertTrue(java.util.Arrays.asList(commandLine.getCommandSpec().aliases()).contains("restore"));
        assertNotNull(commandLine.getCommandSpec().findOption("--dir"));
        assertNotNull(commandLine.getCommandSpec().findOption("--plugin-dir"));
        assertNotNull(commandLine.getCommandSpec().findOption("--backup"));
        assertNotNull(commandLine.getCommandSpec().findOption("--dry-run"));
        assertNotNull(commandLine.getCommandSpec().findOption("--json"));
        assertEquals(1, commandLine.getCommandSpec().positionalParameters().size());
    }
}
