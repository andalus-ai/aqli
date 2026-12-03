/*
 * MIT License
 *
 * Copyright (c) 2026 Kayys.tech
 */

package tech.kayys.aqli.cli.commands.modules.report;

import tech.kayys.aqli.cli.util.ExternalPluginClasspath;
import tech.kayys.aqli.cli.util.PluginDirectoryReadinessReports;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Projects the already-resolved plugin directory scope and inspection into the modules CLI report.
 *
 * <p>Directory resolution and JAR inspection remain owned by {@link ExternalPluginClasspath};
 * this class only preserves the CLI report shape and its actionable default-directory hint.</p>
 */
public final class PluginDirectoryScopeReport {
    private PluginDirectoryScopeReport() {
    }

    public static Map<String, Object> report(
            ExternalPluginClasspath.PluginDirectoryReport directories,
            ExternalPluginClasspath.PluginDirectoryInspection inspection) {
        if (directories == null) {
            throw new IllegalArgumentException("Plugin directory report must not be null");
        }

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("commandDirectories", ExternalPluginClasspath.display(directories.commandDirectories()));
        report.put("configuredDirectories", ExternalPluginClasspath.display(directories.configuredDirectories()));
        report.put("activeDirectories", ExternalPluginClasspath.display(directories.activeDirectories()));
        report.put("defaultDirectory", directories.defaultDirectory().toString());
        report.put("defaultDirectoryExists", directories.defaultDirectoryExists());
        report.put("defaultDirectoryAutoloadEnabled", directories.defaultDirectoryAutoloadEnabled());
        report.put("defaultDirectoryActive", directories.defaultDirectoryActive());
        report.put("jarReadiness", PluginDirectoryReadinessReports.report(inspection));
        if (directories.defaultDirectoryExists() && !directories.defaultDirectoryAutoloadEnabled()
                && directories.commandDirectories().isEmpty()) {
            report.put("hint", "Pass --plugin-dir " + directories.defaultDirectory()
                    + " or set AQLI_PLUGIN_AUTOLOAD_DEFAULT_DIR=true to load the default plugin directory.");
        } else {
            report.put("hint", null);
        }
        return report;
    }
}
