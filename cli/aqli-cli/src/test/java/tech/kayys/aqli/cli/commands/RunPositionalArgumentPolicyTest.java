package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import tech.kayys.aqli.cli.commands.audio.AudioRunOptions;

class RunPositionalArgumentPolicyTest {

    @Test
    void repairsMissingSpaceBeforeOutput() {
        AudioRunOptions audio = audioOptions("female--output");

        RunPositionalArgumentPolicy.Result result =
                RunPositionalArgumentPolicy.repair(
                        List.of("/tmp/audio.wav"), null, audio, silentError());

        assertTrue(result.accepted());
        assertEquals("/tmp/audio.wav", result.outputPath());
        assertEquals("female", result.audioOptions().voice());
        assertTrue(result.positionalArgs().isEmpty());
    }

    @Test
    void rejectsUnexpectedPositionalArguments() {
        RunPositionalArgumentPolicy.Result result =
                RunPositionalArgumentPolicy.repair(
                        List.of("one", "two"), null, audioOptions(null), silentError());

        assertFalse(result.accepted());
        assertEquals(List.of("one", "two"), result.positionalArgs());
    }

    private static AudioRunOptions audioOptions(String voice) {
        return new AudioRunOptions(
                voice, null, null, null, false,
                null, null, null, null, null,
                null, null, false, false, false,
                null, null, null, false,
                null, null, null, null, false,
                false, false, false, null);
    }

    private static PrintStream silentError() {
        return new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8);
    }
}
