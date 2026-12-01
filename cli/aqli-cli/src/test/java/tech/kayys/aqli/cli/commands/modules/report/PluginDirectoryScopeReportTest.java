/*
 * MIT License
 *
 * Copyright (c) 2026 Kayys.tech
 */

package tech.kayys.aqli.cli.commands.modules.report;

import org.junit.jupiter.api.Test;
import tech.kayys.aqli.cli.util.ExternalPluginClasspath;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PluginDirectoryScopeReportTest {
    @Test
    void projectsDirectorySourcesReadinessAndDefaultDirectoryHint() {
        Path commandDirectory = Path.of("/tmp/aqli-command-plugins");
        Path configuredDirectory = Path.of("/tmp/aqli-configured-plugins");
        Path defaultDirectory = Path.of("/tmp/aqli-default-plugins");
        var directories = new ExternalPluginClasspath.PluginDirectoryReport(
                List.of(commandDirectory),
                List.of(configuredDirectory),
                defaultDirectory,
                true,
                false);
        var inspection = new ExternalPluginClasspath.PluginDirectoryInspection(
                List.of(commandDirectory, configuredDirectory),
                List.of(),
                List.of("inspection warning"));

        Map<String, Object> report = PluginDirectoryScopeReport.report(directories, inspection);

        assertEquals(List.of(commandDirectory.toAbsolutePath().normalize().toString()),
                report.get("commandDirectories"));
        assertEquals(List.of(configuredDirectory.toAbsolutePath().normalize().toString()),
                report.get("configuredDirectories"));
        assertEquals(
                List.of(
                        commandDirectory.toAbsolutePath().normalize().toString(),
                        configuredDirectory.toAbsolutePath().normalize().toString()),
                report.get("activeDirectories"));
        assertEquals(defaultDirectory.toAbsolutePath().normalize().toString(), report.get("defaultDirectory"));
        assertEquals(true, report.get("defaultDirectoryExists"));
        assertEquals(false, report.get("defaultDirectoryAutoloadEnabled"));
        assertEquals(false, report.get("defaultDirectoryActive"));
        assertTrue(((Map<?, ?>) report.get("jarReadiness")).containsKey("errors"));
        assertEquals(List.of("inspection warning"),
                ((Map<?, ?>) report.get("jarReadiness")).get("errors"));
        assertTrue(((String) report.get("hint")).contains("--plugin-dir " + defaultDirectory));
    }

    @Test
    void omitsHintWhenDefaultDirectoryIsAutoloadedOrCommandDirectoryIsExplicit() {
        Path defaultDirectory = Path.of("/tmp/aqli-default-plugins");
        var autoloaded = new ExternalPluginClasspath.PluginDirectoryReport(
                List.of(), List.of(), defaultDirectory, true, true);
        var explicit = new ExternalPluginClasspath.PluginDirectoryReport(
                List.of(Path.of("/tmp/explicit")), List.of(), defaultDirectory, true, false);
        var inspection = new ExternalPluginClasspath.PluginDirectoryInspection(List.of(), List.of(), List.of());

        assertNull(PluginDirectoryScopeReport.report(autoloaded, inspection).get("hint"));
        assertNull(PluginDirectoryScopeReport.report(explicit, inspection).get("hint"));
    }

    @Test
    void rejectsMissingDirectorySnapshot() {
        assertThrows(IllegalArgumentException.class,
                () -> PluginDirectoryScopeReport.report(null,
                        new ExternalPluginClasspath.PluginDirectoryInspection(List.of(), List.of(), List.of())));
    }
}
