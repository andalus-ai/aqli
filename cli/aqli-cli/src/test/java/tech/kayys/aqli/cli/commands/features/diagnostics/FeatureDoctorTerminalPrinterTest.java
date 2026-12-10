package tech.kayys.aqli.cli.commands.features.diagnostics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

class FeatureDoctorTerminalPrinterTest {

    @Test
    void rendersRuntimeRootsCollisionsAndJarDetailsInStableOrder() {
        FeatureDoctorTerminalPrinter.Report report = new FeatureDoctorTerminalPrinter.Report(
                "2.0.0",
                "25",
                true,
                false,
                List.of("-Daqli.features.path=/legacy"),
                "AQLI_EXTENSION_PATH",
                "aqli.extensions.path",
                List.of(new FeatureDoctorTerminalPrinter.Root("directory", "/extensions")),
                List.of(new FeatureDoctorTerminalPrinter.Collision(
                        "pipeline", "text.generate", List.of("/a.jar (manifest)", "/b.jar (manifest)"))),
                List.of(new FeatureDoctorTerminalPrinter.Jar(
                        "ok",
                        "/extensions/sample.jar",
                        null,
                        "sample (Sample) v1.0",
                        "META-INF/aqli-extension.json",
                        "pipeline:text.generate",
                        "lock: tracked sha256=abc123\ntokenizer metadata: ready",
                        List.of("sample.Provider"),
                        List.of("sample.Adapter"),
                        List.of("sample.ModelFamily"),
                        "ready",
                        List.of(),
                        List.of("optional capability is unavailable"),
                        List.of(),
                        null)));

        String output = render(report);

        assertTrue(output.contains("Runtime: Aqli 2.0.0, Java 25"));
        assertTrue(output.contains("Extension loading: JVM dynamic jars enabled"));
        assertTrue(output.contains("  warning   -Daqli.features.path=/legacy"));
        assertTrue(output.contains("  directory /extensions"));
        assertTrue(output.contains("pipeline"));
        assertTrue(output.contains("text.generate"));
        assertTrue(output.contains("    lock: tracked sha256=abc123"));
        assertTrue(output.contains("    tokenizer metadata: ready"));
        assertTrue(output.contains("    adapter provider: sample.Adapter"));
        assertTrue(output.contains("    plugin install: ready"));
        assertTrue(output.contains("    warning: optional capability is unavailable"));
        assertTrue(output.indexOf("Roots:") < output.indexOf("Collisions:"));
        assertTrue(output.indexOf("Collisions:") < output.indexOf("Jars:"));
    }

    @Test
    void reportsEmptyRootsAndJarsWithoutInventingSections() {
        FeatureDoctorTerminalPrinter.Report report = new FeatureDoctorTerminalPrinter.Report(
                "dev", "25", false, true, List.of(),
                "AQLI_EXTENSION_PATH", "aqli.extensions.path",
                List.of(), List.of(), List.of());

        assertEquals(
                "Extension Path Doctor\n"
                        + "---------------------\n"
                        + "Runtime: Aqli dev, Java 25\n"
                        + "Extension loading: native image AOT-only\n"
                        + "Native image note: extension jars can be inspected here, but runtime pipelines must be included ahead of time.\n"
                        + "No extension roots configured.\n"
                        + "Jars: none found\n",
                render(report));
    }

    @Test
    void rendersRepairSummaryAndSkipsUnchangedOperations() {
        FeatureDoctorTerminalPrinter.RepairReport report = new FeatureDoctorTerminalPrinter.RepairReport(
                false,
                List.of(
                        new FeatureDoctorTerminalPrinter.RepairOperation(
                                "/extensions/updated.jar", "refresh", "changed", "lock refreshed"),
                        new FeatureDoctorTerminalPrinter.RepairOperation(
                                "/extensions/clean.jar", "verify", "unchanged", "")));

        assertEquals(
                "Extension Lock Repair\\n"
                        + "---------------------\\n"
                        + "Applied: 2 operation(s), 1 changed, 1 unchanged, 0 skipped, 0 error\\n"
                        + "  changed      refresh            /extensions/updated.jar\\n"
                        + "    lock refreshed\\n",
                renderRepair(report));
    }

    @Test
    void rendersLegacyMigrationHintsOnlyWhenMigrationNeedsAttention() {
        FeatureDoctorTerminalPrinter.LegacyMigrationReport report =
                new FeatureDoctorTerminalPrinter.LegacyMigrationReport(
                        "/legacy/features", "/extensions", 2, 1, 0, true);

        assertEquals(
                "Legacy migration:\\n"
                        + "  source    /legacy/features (migration-only, not a runtime extension path)\\n"
                        + "  info      2 legacy jar(s) are already represented in /extensions\\n"
                        + "  next      aqli extensions finalize-migration --dry-run\\n"
                        + "  info      1 legacy jar(s) are not installed in /extensions\\n"
                        + "  next      aqli extensions migrate --dry-run\\n",
                renderLegacy(report));
    }

    @Test
    void omitsCleanLegacyMigrationStatus() {
        assertEquals("", renderLegacy(new FeatureDoctorTerminalPrinter.LegacyMigrationReport(
                "/legacy/features", "/extensions", 0, 0, 0, false)));
    }

    private static String renderRepair(FeatureDoctorTerminalPrinter.RepairReport report) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            FeatureDoctorTerminalPrinter.printRepair(report, output);
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }

    private static String renderLegacy(FeatureDoctorTerminalPrinter.LegacyMigrationReport report) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            FeatureDoctorTerminalPrinter.printLegacyMigrationStatus(report, output);
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }

    private static String render(FeatureDoctorTerminalPrinter.Report report) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            FeatureDoctorTerminalPrinter.print(report, output);
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }
}
