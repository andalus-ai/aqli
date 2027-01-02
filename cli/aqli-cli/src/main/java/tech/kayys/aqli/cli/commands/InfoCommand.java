package tech.kayys.aqli.cli.commands;
import tech.kayys.aqli.sdk.route.*;
import tech.kayys.aqli.safetensor.engine.route.*;

import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import picocli.CommandLine.Command;
import tech.kayys.aqli.cli.util.CLIUtils;
import tech.kayys.aqli.sdk.AqliSdkBuilder;
import tech.kayys.aqli.sdk.core.AqliSdk;
import tech.kayys.aqli.sdk.model.SystemInfo;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import io.quarkus.arc.Unremovable;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Comparator;

/**
 * Display system information and available adapters/providers using AqliSdk.
 * Usage: aqli info [--json] [modelRef]
 */
@Dependent
@Unremovable
@Command(name = "info", mixinStandardHelpOptions = true, description = "Display system info and available adapters")
public class InfoCommand implements Runnable {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Inject
    AqliSdk sdk;

    @Parameters(index = "0", description = "Optional model reference (ID, short ID, or name) to inspect", arity = "0..1")
    String modelRef;

    @Option(names = { "--json" }, description = "Print system or model info as JSON")
    boolean json;

    @Override
    public void run() {
        try {
            if (modelRef != null && !modelRef.isBlank()) {
                printDetailedModelInfo(modelRef.trim());
                return;
            }

            // Default behavior: system info
            SystemInfo systemInfo = createSystemInfo();
            List<String> providers = discoverProviders();
            if (json) {
                printSystemInfoJson(systemInfo, providers);
                return;
            }
            printSystemInfo(systemInfo);
            printProviders(providers);
            printLocalModels();

        } catch (Exception e) {
            System.err.println("Failed to retrieve information: " + e.getMessage());
        }
    }

    private void printDetailedModelInfo(String ref) {
        var entryOpt = LocalModelIndex.find(ref);
        if (entryOpt.isEmpty()) {
            System.err.println("Model not found: " + ref);
            return;
        }
        LocalModelIndex.Entry e = entryOpt.get();
        if (json) {
            try {
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("name", e.name);
                out.put("id", e.id);
                out.put("shortId", e.shortId);
                out.put("architecture", e.architecture);
                out.put("format", e.format);
                out.put("sizeBytes", e.sizeBytes);
                out.put("updatedAt", e.updatedAt);
                out.put("runnable", e.runnable);
                out.put("path", e.path);
                if (e.quantStrategy != null) {
                    Map<String, Object> quant = new LinkedHashMap<>();
                    quant.put("strategy", e.quantStrategy);
                    quant.put("bits", e.quantBits);
                    if (e.quantGroupSize > 0) {
                        quant.put("groupSize", e.quantGroupSize);
                    }
                    if (e.quantSourceModel != null) {
                        quant.put("sourceModel", e.quantSourceModel);
                    }
                    out.put("quantization", quant);
                }
                System.out.println(JSON.writerWithDefaultPrettyPrinter().writeValueAsString(out));
            } catch (Exception ex) {
                System.err.println("Failed to serialize model info: " + ex.getMessage());
            }
            return;
        }

        System.out.println("\n┌──────────────────────── Model Information ─────────────────────────┐");
        System.out.printf("│ %-18s │ %-36s │%n", "Name", truncate(e.name, 36));
        System.out.printf("│ %-18s │ %-36s │%n", "Internal ID", truncate(e.id, 36));
        System.out.printf("│ %-18s │ %-36s │%n", "Short ID", e.shortId);
        System.out.printf("│ %-18s │ %-36s │%n", "Architecture", e.architecture != null ? e.architecture : "unknown");
        System.out.printf("│ %-18s │ %-36s │%n", "Format", e.format != null ? e.format.toUpperCase() : "n/a");
        System.out.printf("│ %-18s │ %-36s │%n", "Size", CLIUtils.formatSize(e.sizeBytes));
        System.out.printf("│ %-18s │ %-36s │%n", "Modified", e.updatedAt != null ? e.updatedAt.substring(0, 10) : "n/a");
        System.out.printf("│ %-18s │ %-36s │%n", "Runnable", e.runnable ? "yes" : "no");
        
        if (e.quantStrategy != null) {
            System.out.println("├─────────────────── Quantization Details ───────────────────────────┤");
            System.out.printf("│ %-18s │ %-36s │%n", "Strategy", e.quantStrategy);
            System.out.printf("│ %-18s │ %-36d │%n", "Bits", e.quantBits);
            if (e.quantGroupSize > 0) {
                System.out.printf("│ %-18s │ %-36d │%n", "Group Size", e.quantGroupSize);
            }
            if (e.quantSourceModel != null) {
                System.out.printf("│ %-18s │ %-36s │%n", "Source Model", truncate(e.quantSourceModel, 36));
            }
        }
        
        System.out.println("├─────────────────── Filesystem Location ────────────────────────────┤");
        String path = e.path;
        if (path != null) {
            if (path.length() <= 36) {
                System.out.printf("│ %-18s │ %-36s │%n", "Path", path);
            } else {
                System.out.printf("│ %-18s │ %-36s │%n", "Path", truncate(path, 36));
                System.out.printf("│ %-18s │ %-36s │%n", "", path.substring(Math.min(path.length(), 36)));
            }
        }
        System.out.println("└────────────────────────────────────────────────────────────────────┘");
    }

    private SystemInfo createSystemInfo() {
        Runtime runtime = Runtime.getRuntime();

        return SystemInfo.builder()
                .cliVersion(getCliVersion())
                .javaVersion(System.getProperty("java.version"))
                .osName(System.getProperty("os.name"))
                .osVersion(System.getProperty("os.version"))
                .osArch(System.getProperty("os.arch"))
                .userName(System.getProperty("user.name"))
                .userHome(System.getProperty("user.home"))
                .totalMemory(runtime.totalMemory())
                .freeMemory(runtime.freeMemory())
                .maxMemory(runtime.maxMemory())
                .availableProcessors(runtime.availableProcessors())
                .build();
    }

    private String getCliVersion() {
        // Try to get version from manifest or fallback to default
        String version = getClass().getPackage().getImplementationVersion();
        return version != null ? version : "1.0.0";
    }

    private void printSystemInfo(SystemInfo systemInfo) throws Exception {
        // Detect kernel platform
        tech.kayys.aqli.plugin.kernel.KernelPlatform platform =
                tech.kayys.aqli.plugin.kernel.KernelPlatformDetector.detect();
        java.util.Map<String, String> platformMeta =
                tech.kayys.aqli.plugin.kernel.KernelPlatformDetector.getPlatformMetadata(platform);
        java.util.List<tech.kayys.aqli.plugin.kernel.KernelPlatform> availablePlatforms =
                tech.kayys.aqli.plugin.kernel.KernelPlatformDetector.getAvailablePlatforms();

        System.out.println("┌────────────────────────────────────────────────────────────┐");
        System.out.println("│                   Aqli Inference CLI                      │");
        System.out.println("├────────────────────────────────────────────────────────────┤");
        System.out.printf("│ %-18s │ %-36s │%n", "Version", systemInfo.getCliVersion());
        System.out.printf("│ %-18s │ %-36s │%n", "Java Version", systemInfo.getJavaVersion());
        System.out.printf("│ %-18s │ %-36s │%n", "OS Name", systemInfo.getOsName());
        System.out.printf("│ %-18s │ %-36s │%n", "OS Version", systemInfo.getOsVersion());
        System.out.printf("│ %-18s │ %-36s │%n", "OS Architecture", systemInfo.getOsArch());
        System.out.printf("│ %-18s │ %-36d │%n", "Available Cores", systemInfo.getAvailableProcessors());
        System.out.printf("│ %-18s │ %-36s │%n", "Memory", systemInfo.getMemoryFormatted());
        System.out.printf("│ %-18s │ %-36s │%n", "User", systemInfo.getUserName());
        System.out.printf("│ %-18s │ %-36s │%n", "Home Directory", systemInfo.getUserHome());
        System.out.println("├──────────────────── Kernel / GPU ──────────────────────────┤");
        System.out.printf("│ %-18s │ %-36s │%n", "Active Kernel",
                platform.getDisplayName());
        System.out.printf("│ %-18s │ %-36s │%n", "Available",
                availablePlatforms.stream()
                        .map(tech.kayys.aqli.plugin.kernel.KernelPlatform::getDisplayName)
                        .reduce((a, b) -> a + ", " + b).orElse("CPU"));
        if (!platformMeta.isEmpty()) {
            platformMeta.forEach((k, v) ->
                    System.out.printf("│ %-18s │ %-36s │%n", "  " + k, truncate(v, 36)));
        }
        System.out.println("├──────────────────── Runtime Context ───────────────────────┤");
        // Active model & provider from SDK
        String activeModel = sdk.resolveDefaultModel().orElse("(none)");
        String activeProvider = "sdk";
        String activeFormat = resolveActiveFormat(activeModel);
        System.out.printf("│ %-18s │ %-36s │%n", "Active Model", truncate(activeModel, 36));
        System.out.printf("│ %-18s │ %-36s │%n", "Model Format", activeFormat);
        System.out.printf("│ %-18s │ %-36s │%n", "Provider", activeProvider);
        System.out.println("└────────────────────────────────────────────────────────────┘");
    }

    private String resolveActiveFormat(String modelId) {
        try {
            var models = sdk.listModels(0, 100);
            for (var m : models) {
                if (m.getModelId() != null && m.getModelId().equals(modelId)) {
                    return m.getFormat() != null ? m.getFormat() : "N/A";
                }
            }
        } catch (Exception ignored) {
        }
        return "N/A";
    }

    private List<String> discoverProviders() {
        try {
            return AqliSdkBuilder.availableProviders();
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private void printSystemInfoJson(SystemInfo systemInfo, List<String> providers) throws Exception {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("cliVersion", systemInfo.getCliVersion());
        out.put("javaVersion", systemInfo.getJavaVersion());
        out.put("osName", systemInfo.getOsName());
        out.put("osVersion", systemInfo.getOsVersion());
        out.put("osArch", systemInfo.getOsArch());
        out.put("availableProcessors", systemInfo.getAvailableProcessors());
        out.put("totalMemoryBytes", systemInfo.getTotalMemory());
        out.put("freeMemoryBytes", systemInfo.getFreeMemory());
        out.put("maxMemoryBytes", systemInfo.getMaxMemory());
        out.put("sdkProviders", providers);
        List<Map<String, Object>> models = LocalModelIndex.refreshFromDisk().stream()
                .sorted(Comparator.comparing((LocalModelIndex.Entry e) -> LocalModelIndex.parseInstant(e.updatedAt))
                        .reversed())
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", e.id);
                    m.put("name", modelDisplay(e));
                    m.put("format", e.format);
                    m.put("source", e.source != null ? e.source : "local");
                    m.put("runnable", e.runnable);
                    m.put("path", e.path);
                    return m;
                })
                .toList();
        out.put("localModels", models);
        System.out.println(JSON.writerWithDefaultPrettyPrinter().writeValueAsString(out));
    }

    private void printProviders(List<String> providers) {
        try {
            if (providers.isEmpty()) {
                System.out.println("\nNo SDK providers discovered on classpath.");
                return;
            }

            System.out.println("\n┌──────────────────────── Available SDK Providers ───────────────────┐");
            for (String provider : providers) {
                System.out.printf("│ - %-64s │%n", truncate(provider, 64));
            }
            System.out.printf("│ Total: %-59d │%n", providers.size());
            System.out.println("└────────────────────────────────────────────────────────────────────┘");

        } catch (Exception e) {
            System.err.println("Failed to retrieve provider information: " + e.getMessage());
        }
    }

    private void printLocalModels() {
        try {
            List<LocalModelIndex.Entry> entries = LocalModelIndex.refreshFromDisk().stream()
                    .sorted(Comparator.comparing((LocalModelIndex.Entry e) -> LocalModelIndex.parseInstant(e.updatedAt))
                            .reversed())
                    .toList();

            if (entries.isEmpty()) {
                System.out.println("\nNo local models found.");
                return;
            }

            System.out.println("\n┌──────────────────────── Local Models ──────────────────────────────┐");
            System.out.printf("│ %-20s │ %-12s │ %-7s │ %-7s │%n", "MODEL", "FORMAT", "SOURCE", "RUN");
            System.out.println("├────────────────────────────────────────────────────────────────────┤");
            for (LocalModelIndex.Entry e : entries) {
                String display = modelDisplay(e);
                System.out.printf("│ %-20s │ %-12s │ %-7s │ %-7s │%n",
                        truncate(display, 20),
                        truncate(e.format != null ? e.format : "n/a", 12),
                        truncate(e.source != null ? e.source : "local", 7),
                        e.runnable ? "yes" : "no");
                if (e.path != null && !e.path.isBlank()) {
                    System.out.println("│   path: " + truncate(e.path, 58));
                }
            }
            System.out.printf("│ Total: %-52d │%n", entries.size());
            System.out.println("└────────────────────────────────────────────────────────────────────┘");
        } catch (Exception e) {
            System.err.println("Failed to retrieve local model details: " + e.getMessage());
        }
    }

    private String modelDisplay(LocalModelIndex.Entry e) {
        if (e == null) {
            return "unknown";
        }
        if (e.name != null && !e.name.isBlank()) {
            return e.name;
        }
        if (e.path != null && !e.path.isBlank()) {
            try {
                Path p = Path.of(e.path);
                if (p.getFileName() != null) {
                    return p.getFileName().toString();
                }
            } catch (Exception ignored) {
                // fallback below
            }
        }
        return e.id != null ? e.id : "unknown";
    }

    private String truncate(String str, int maxLen) {
        if (str == null)
            return "";
        return str.length() > maxLen ? str.substring(0, maxLen - 3) + "..." : str;
    }
}
