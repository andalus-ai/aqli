package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import picocli.CommandLine;

class DoctorCommandTest {

    @Test
    void extensionCommandRegistersDoctorAsTopLevelSubcommand() {
        CommandLine extensions = new CommandLine(new FeaturesCommand());

        CommandLine doctor = extensions.getSubcommands().get("doctor");

        assertTrue(doctor != null);
        assertEquals(DoctorCommand.class, doctor.getCommand().getClass());
        assertTrue(doctor.getCommandSpec().optionsMap().containsKey("--repair"));
        assertTrue(doctor.getCommandSpec().optionsMap().containsKey("--dry-run"));
    }
}
