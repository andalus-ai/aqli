package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import picocli.CommandLine;
import tech.kayys.aqli.cli.AqliCommand;

class DoctorCommandTest {

    @Test
    void extensionCommandRegistersDoctorAsTopLevelSubcommand() {
        CommandLine extensions = new CommandLine(new FeaturesCommand());

        CommandLine doctor = extensions.getSubcommands().get("doctor");

        assertTrue(doctor != null);
        assertEquals(FeaturesCommand.Doctor.class, doctor.getCommand().getClass());
        assertTrue(doctor.getCommandSpec().optionsMap().containsKey("--repair"));
        assertTrue(doctor.getCommandSpec().optionsMap().containsKey("--dry-run"));
    }

    @Test
    void rootCliRegistersDoctorAndInfoSupportsHelpAndJson() {
        CommandLine root = new CommandLine(new AqliCommand());

        CommandLine doctor = root.getSubcommands().get("doctor");
        assertTrue(doctor != null);
        assertEquals(DoctorCommand.class, doctor.getCommand().getClass());

        CommandLine info = root.getSubcommands().get("info");
        assertTrue(info != null);
        assertTrue(info.getCommandSpec().optionsMap().containsKey("--json"));
        assertTrue(info.getCommandSpec().optionsMap().containsKey("--help"));
    }
}
