package tech.kayys.aqli.cli.commands.features.diagnostics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class FeatureDoctorSummaryTest {

    @Test
    void mapsAllSummaryCountsAndDerivesExitCodeFromErrors() {
        FeatureDoctorSummary summary = new FeatureDoctorSummary(
                2, 5, 3, 1, 1, 2, 1, 2, 1, 1, 3, 1, 1);

        assertEquals(1, summary.exitCode());
        assertEquals(2, summary.toMap().get("roots"));
        assertEquals(5, summary.toMap().get("jars"));
        assertEquals(2, summary.toMap().get("plugin_install_candidates"));
        assertEquals(1, summary.toMap().get("tokenizer_lock_stale"));
    }

    @Test
    void rendersStableTerminalSummary() {
        FeatureDoctorSummary summary = new FeatureDoctorSummary(
                2, 5, 3, 1, 0, 2, 1, 2, 1, 1, 3, 1, 1);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            FeatureDoctorTerminalPrinter.printSummary(summary, output);
        }

        assertEquals(
                System.lineSeparator()
                        + "Summary: 2 root(s), 5 jar(s), 3 ok, 1 warning, 0 error, 2 collision(s), "
                        + "1 ignored legacy path setting(s), 1 plugin-ready, 1 plugin-not-ready, "
                        + "tokenizer-lock 3 ok/1 missing/1 stale"
                        + System.lineSeparator(),
                bytes.toString(StandardCharsets.UTF_8));
    }
}
