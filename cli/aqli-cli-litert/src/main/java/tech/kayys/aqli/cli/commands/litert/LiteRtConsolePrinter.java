package tech.kayys.aqli.cli.commands.litert;

import tech.kayys.aqli.provider.litert.LiteRTRunArguments;
import tech.kayys.aqli.provider.litert.LiteRTRouteResolver;
import tech.kayys.aqli.provider.litert.LiteRTDaemonProtocol;
import tech.kayys.aqli.provider.litert.LiteRTConversationExecutor;
import tech.kayys.aqli.provider.litert.LiteRTEngineCache;
import tech.kayys.aqli.provider.litert.LiteRTEngineLease;
import tech.kayys.aqli.sdk.route.*;
import tech.kayys.aqli.observability.ObservabilityManager;
import tech.kayys.aqli.metrics.MetricsRegistry;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.common.AttributesBuilder;

import com.google.ai.edge.litertlm.Backend;
import com.google.ai.edge.litertlm.Conversation;
import com.google.ai.edge.litertlm.ConversationConfig;
import com.google.ai.edge.litertlm.Engine;
import com.google.ai.edge.litertlm.EngineConfig;
import com.google.ai.edge.litertlm.ExperimentalFlags;
import com.google.ai.edge.litertlm.LogSeverity;
import com.google.ai.edge.litertlm.SamplerConfig;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import tech.kayys.aqli.cli.commands.LiteRtLmStandaloneRunner;
import tech.kayys.aqli.cli.commands.LocalModelIndex;
import tech.kayys.aqli.cli.commands.StandaloneRunProtocol;

/**
 * Formats CLI output, headers, execution route banners, and stats for LiteRT-LM standalone runs.
 */
public final class LiteRtConsolePrinter {

    private LiteRtConsolePrinter() {
    }

    public static void printPrewarmUsage(PrintStream out) {
        out.println("Usage: aqli prewarm --provider litert --model MODEL [--backend metal|cpu]");
        out.println("       aqli warmup  --provider litert --model MODEL [--backend metal|cpu]");
        out.println();
        out.println("Preloads the official LiteRT-LM daemon and opens the selected Metal/CPU engine");
        out.println("so the next matching aqli run can skip cold engine initialization.");
    }


    public static void printFastRunStats(
            PrintStream out,
            int streamUpdates,
            int outputTokens,
            long startNanos,
            long beforeEngineInitNanos,
            long afterEngineInitNanos,
            long afterConversationCreateNanos,
            long firstChunkNanos,
            long endNanos) {
        long durationMs = TimeUnit.NANOSECONDS.toMillis(Math.max(0L, endNanos - startNanos));
        double durationSeconds = durationMs / 1000.0d;
        double speed = durationSeconds > 0.0d ? outputTokens / durationSeconds : 0.0d;
        double loadMs = nanosToMillis(Math.max(0L, afterEngineInitNanos - beforeEngineInitNanos));
        boolean hasTtft = firstChunkNanos > 0L;
        double ttftMs = hasTtft ? nanosToMillis(Math.max(0L, firstChunkNanos - startNanos)) : -1.0d;
        double engineTtftMs = hasTtft
                ? nanosToMillis(Math.max(0L, firstChunkNanos - afterConversationCreateNanos))
                : -1.0d;
        double tokenLatencyMs = outputTokens > 0
                ? nanosToMillis(Math.max(0L, endNanos - (hasTtft ? firstChunkNanos : startNanos))) / outputTokens
                : 0.0d;

        if (hasTtft) {
            out.printf("%n[Stream updates: %d, Duration: %.2fs, Speed: %.2f t/s, TTFT: %.2f ms]%n",
                    streamUpdates, durationSeconds, speed, ttftMs);
        } else {
            out.printf("%n[Stream updates: %d, Duration: %.2fs, Speed: %.2f t/s]%n",
                    streamUpdates, durationSeconds, speed);
        }
        out.println("Performance Metrics:");
        out.printf("  load time      = %9.2f ms%n", loadMs);
        out.printf("  generation     = %9.2f t/s (%d tokens)%n", speed, outputTokens);
        if (hasTtft) {
            out.printf("  latency (ttft) = %9.2f ms%n", ttftMs);
            out.printf("  engine ttft    = %9.2f ms (model-ready)%n", engineTtftMs);
        }
        out.printf("  token latency  = %9.2f ms/token%n%n", tokenLatencyMs);

        try {
            ObservabilityManager obs = ObservabilityManager.global();
            if (obs != null) {
                MetricsRegistry reg = obs.getMetricsRegistry();
                AttributesBuilder attrs = Attributes.builder()
                        .put("engine", "litert")
                        .put("fast_path", true);

                Attributes finalAttrs = attrs.build();
                reg.record("aqli.llm.generation.duration", durationMs, finalAttrs);
                reg.record("aqli.llm.generation.speed", speed, finalAttrs);
                reg.record("aqli.llm.generation.token_latency", tokenLatencyMs, finalAttrs);
                reg.record("aqli.llm.model.open_time", loadMs, finalAttrs);
                if (hasTtft) {
                    reg.record("aqli.llm.native.prefill", ttftMs, finalAttrs);
                }
            }
        } catch (Exception e) {
            // Ignore telemetry exceptions
        }
    }

    public static double nanosToMillis(long nanos) {
        return nanos / 1_000_000.0d;
    }

    public static void printRunHeader(Path modelPath, LiteRTRunArguments args, PrintStream out) {
        printBanner(out);
        if (shouldPrintResolvedModelPath(modelPath, args)) {
            out.printf("Resolved local model index entry: %s%n", modelPath);
        }
        out.printf("Model: %s%n", modelPath);
        out.printf("Provider: litert, format=%s%n", liteRtModelFormat(modelPath));
    }

    public static void printExecutionRoute(PrintStream out, LiteRTEngineLease<Engine> lease, String runnerName) {
        out.println(executionRouteLine(lease.backendName(), runnerName));
        out.println("--------------------------------------------------");
    }

    public static String liteRtModelFormat(Path modelPath) {
        if (modelPath == null || modelPath.getFileName() == null) {
            return "litert";
        }
        String name = modelPath.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".litertlm")) {
            return "litertlm";
        }
        if (name.endsWith(".tflite") || name.endsWith(".tfl")) {
            return "tflite";
        }
        if (name.endsWith(".task")) {
            return "task";
        }
        return "litert";
    }

    public static String executionRouteLine(String backendName, String runnerName) {
        String backend = backendName == null || backendName.isBlank() ? "unknown" : backendName;
        return "Execution route: litert (backend=" + backend + ") [" + executionRouteTag(runnerName) + "]";
    }

    public static String executionRouteTag(String runnerName) {
        String normalized = runnerName == null ? "" : runnerName.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("daemon")) {
            return "official_litert_lm_jvm_daemon";
        }
        return "official_litert_lm_jvm_fast_path";
    }

    public static void printBanner(PrintStream out) {
        String boldYellow = "\u001B[1m\u001B[33m";
        String reset = "\u001B[0m";
        out.println(boldYellow + "    ___    ____    __    ____" + reset);
        out.println(boldYellow + "   /   |  / __ \\  / /   /  _/" + reset);
        out.println(boldYellow + "  / /| | / / / / / /    / /  " + reset);
        out.println(boldYellow + " / ___ |/ /_/ / / /____/ /   " + reset);
        out.println(boldYellow + "/_/  |_|\\___\\_\\/_____/___/   " + reset);
        out.println();
    }

    public static boolean shouldPrintResolvedModelPath(Path modelPath, LiteRTRunArguments args) {
        if (args == null || args.model() == null || args.model().isBlank() || args.modelFile() != null) {
            return false;
        }
        try {
            Path requested = Path.of(args.model());
            Path resolved = requested.isAbsolute()
                    ? requested.toAbsolutePath().normalize()
                    : Path.of("").toAbsolutePath().resolve(requested).normalize();
            return !resolved.equals(modelPath.toAbsolutePath().normalize());
        } catch (Exception ignored) {
            return true;
        }
    }

}
