package tech.kayys.aqli.cli.runtime;

import java.io.PrintStream;

import tech.kayys.aqli.cli.chat.ChatUIRenderer;
import tech.kayys.aqli.plugin.kernel.KernelPlatform;

/** Applies CLI Metal/runtime preflight policy and presentation for `aqli run`. */
public final class RunPlatformPreflightCliHandler {

    public record Result(boolean allowed, boolean metalPlatform) {
    }

    private RunPlatformPreflightCliHandler() {
    }

    public static Result prepare(
            KernelPlatform platform,
            boolean routeReportOnly,
            boolean verbose,
            PrintStream out,
            PrintStream err) {
        boolean metalPlatform = CliMetalRuntime.isMetal(platform);
        if (!routeReportOnly && metalPlatform) {
            CliMetalRuntime.initialize();
        }

        if (!routeReportOnly && verbose) {
            out.println(ChatUIRenderer.CYAN + "Platform: "
                    + platform.getDisplayName() + ChatUIRenderer.RESET);
            if (platform.isCpu()) {
                out.println(ChatUIRenderer.YELLOW
                        + "⚠️  Running on CPU (GPU acceleration not available)"
                        + ChatUIRenderer.RESET);
            } else if (metalPlatform) {
                CliMetalRuntime.NativeStatus status = CliMetalRuntime.status();
                if (status.active()) {
                    out.println(ChatUIRenderer.GREEN
                            + "✓ GPU acceleration enabled" + ChatUIRenderer.RESET);
                } else {
                    out.println(ChatUIRenderer.YELLOW
                            + "⚠️  Metal selected but native runtime is not active (CPU fallback likely)"
                            + ChatUIRenderer.RESET);
                }
                printMetalStatus(status, out);
            } else {
                out.println(ChatUIRenderer.GREEN
                        + "✓ GPU acceleration enabled" + ChatUIRenderer.RESET);
            }
            out.println();
        }

        if (!routeReportOnly
                && metalPlatform
                && !CliMetalRuntime.isNativeActive()
                && !CliMetalRuntime.allowCpuFallbackWhenMetalRequested()) {
            err.println("Error: Metal platform selected but native Metal runtime is not active.");
            err.println("Refusing CPU fallback for this run so performance behavior stays explicit.");
            err.println("Set AQLI_ALLOW_CPU_FALLBACK=true to override.");
            return new Result(false, true);
        }
        return new Result(true, metalPlatform);
    }

    private static void printMetalStatus(CliMetalRuntime.NativeStatus status, PrintStream out) {
        if (status.errorMessage() != null) {
            out.println(ChatUIRenderer.YELLOW
                    + "⚠️  Unable to verify Metal runtime status: " + status.errorMessage()
                    + ChatUIRenderer.RESET);
        } else if (status.active()) {
            out.println(ChatUIRenderer.GREEN
                    + "✓ Metal native backend active: " + status.deviceName()
                    + ChatUIRenderer.RESET);
        } else {
            out.println(ChatUIRenderer.YELLOW
                    + "⚠️  Metal native backend NOT active (device: " + status.deviceName()
                    + "), using CPU fallback path" + ChatUIRenderer.RESET);
        }
    }
}
