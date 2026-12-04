package tech.kayys.aqli.cli.commands.features.diagnostics;

import java.io.PrintStream;
import java.util.List;

/** Renders an already-computed extension doctor report for terminal users. */
public final class FeatureDoctorTerminalPrinter {

    private FeatureDoctorTerminalPrinter() {
    }

    public static void printSummary(FeatureDoctorSummary summary, PrintStream output) {
        output.printf("%nSummary: %d root(s), %d jar(s), %d ok, %d warning, %d error, %d collision(s), %d ignored legacy path setting(s), %d plugin-ready, %d plugin-not-ready, tokenizer-lock %d ok/%d missing/%d stale%n",
                summary.roots(),
                summary.jars(),
                summary.ok(),
                summary.warning(),
                summary.error(),
                summary.collisions(),
                summary.ignoredLegacyPaths(),
                summary.pluginInstallReady(),
                summary.pluginInstallNotReady(),
                summary.tokenizerLockOk(),
                summary.tokenizerLockMissing(),
                summary.tokenizerLockStale());
    }

    public static void print(Report report, PrintStream output) {
        output.println("Extension Path Doctor");
        output.println("---------------------");
        output.printf("Runtime: Aqli %s, Java %s%n", report.aqliVersion(), report.javaVersion());
        output.printf("Extension loading: %s%n",
                report.dynamicExtensionLoading() ? "JVM dynamic jars enabled" : "native image AOT-only");
        if (report.nativeImage()) {
            output.println("Native image note: extension jars can be inspected here, but runtime pipelines must be included ahead of time.");
        }
        if (!report.ignoredLegacyExtensionPaths().isEmpty()) {
            output.println("Ignored legacy extension settings:");
            for (String ignored : report.ignoredLegacyExtensionPaths()) {
                output.printf("  warning   %s%n", ignored);
            }
            output.printf("  hint      Use %s or -D%s; legacy feature paths are migration-only.%n",
                    report.extensionPathEnvironment(), report.extensionPathProperty());
        }
        if (report.roots().isEmpty()) {
            output.println("No extension roots configured.");
        } else {
            output.println("Roots:");
            for (Root root : report.roots()) {
                output.printf("  %-9s %s%n", root.kind(), root.path());
            }
        }
        if (!report.collisions().isEmpty()) {
            output.println("Collisions:");
            for (Collision collision : report.collisions()) {
                output.printf("  warning   %-22s %s%n", collision.kind(), collision.value());
                for (String claim : collision.claims()) {
                    output.printf("    %s%n", claim);
                }
            }
        }
        if (report.jars().isEmpty()) {
            output.println("Jars: none found");
            return;
        }
        output.println("Jars:");
        for (Jar jar : report.jars()) {
            output.printf("  %-10s %s%n", jar.status(), jar.path());
            if (jar.error() != null) {
                output.printf("    error: %s%n", jar.error());
            }
            if (!jar.manifestSummary().isBlank()) {
                output.printf("    manifest: %s%n", jar.manifestSummary());
                if (jar.manifestEntryName() != null && !jar.manifestEntryName().isBlank()) {
                    output.printf("    manifest entry: %s%n", jar.manifestEntryName());
                }
                if (!jar.capabilitiesSummary().isBlank()) {
                    output.printf("    capabilities: %s%n", jar.capabilitiesSummary());
                }
            } else if (jar.manifestError() != null) {
                output.printf("    manifest error: %s%n", jar.manifestError());
            }
            if (!jar.lockAndTokenizerDetails().isBlank()) {
                for (String line : jar.lockAndTokenizerDetails().split("\\n")) {
                    output.printf("    %s%n", line);
                }
            }
            for (String provider : jar.providers()) {
                output.printf("    provider: %s%n", provider);
            }
            for (String provider : jar.adapterProviders()) {
                output.printf("    adapter provider: %s%n", provider);
            }
            for (String provider : jar.modelFamilyProviders()) {
                output.printf("    model-family provider: %s%n", provider);
            }
            if (!jar.pluginInstallStatus().isBlank()) {
                output.printf("    plugin install: %s%n", jar.pluginInstallStatus());
                for (String error : jar.pluginInstallErrors()) {
                    output.printf("    plugin install error: %s%n", error);
                }
            }
            for (String warning : jar.warnings()) {
                output.printf("    warning: %s%n", warning);
            }
            for (String error : jar.validationErrors()) {
                output.printf("    error: %s%n", error);
            }
        }
    }

    public record Report(
            String aqliVersion,
            String javaVersion,
            boolean dynamicExtensionLoading,
            boolean nativeImage,
            List<String> ignoredLegacyExtensionPaths,
            String extensionPathEnvironment,
            String extensionPathProperty,
            List<Root> roots,
            List<Collision> collisions,
            List<Jar> jars) {
        public Report {
            ignoredLegacyExtensionPaths = List.copyOf(ignoredLegacyExtensionPaths);
            roots = List.copyOf(roots);
            collisions = List.copyOf(collisions);
            jars = List.copyOf(jars);
        }
    }

    public record Root(String kind, String path) {
    }

    public record Collision(String kind, String value, List<String> claims) {
        public Collision {
            claims = List.copyOf(claims);
        }
    }

    public record Jar(
            String status,
            String path,
            String error,
            String manifestSummary,
            String manifestEntryName,
            String capabilitiesSummary,
            String lockAndTokenizerDetails,
            List<String> providers,
            List<String> adapterProviders,
            List<String> modelFamilyProviders,
            String pluginInstallStatus,
            List<String> pluginInstallErrors,
            List<String> warnings,
            List<String> validationErrors,
            String manifestError) {
        public Jar {
            providers = List.copyOf(providers);
            adapterProviders = List.copyOf(adapterProviders);
            modelFamilyProviders = List.copyOf(modelFamilyProviders);
            pluginInstallErrors = List.copyOf(pluginInstallErrors);
            warnings = List.copyOf(warnings);
            validationErrors = List.copyOf(validationErrors);
        }
    }
}
