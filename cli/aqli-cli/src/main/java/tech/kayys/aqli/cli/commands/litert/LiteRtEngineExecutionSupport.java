package tech.kayys.aqli.cli.commands.litert;

import tech.kayys.aqli.provider.litert.LiteRTRunArguments;
import tech.kayys.aqli.provider.litert.LiteRTRouteResolver;
import tech.kayys.aqli.provider.litert.LiteRTDaemonProtocol;
import tech.kayys.aqli.provider.litert.LiteRTConversationExecutor;
<<<<<<< HEAD
=======
import tech.kayys.aqli.provider.litert.LiteRTPromptNormalizer;
>>>>>>> a76be94c5c9c0bf2db025bb19a6b57f61b2f34b2
import tech.kayys.aqli.provider.litert.LiteRTEngineCache;
import tech.kayys.aqli.provider.litert.LiteRTEngineLease;
import tech.kayys.aqli.sdk.route.*;
import tech.kayys.aqli.safetensor.engine.route.*;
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
 * Manages LiteRT-LM engine initialization, caching, warmup, and text generation.
 */
public final class LiteRtEngineExecutionSupport {

    private LiteRtEngineExecutionSupport() {
    }

    public static final int DEFAULT_MAX_NUM_TOKENS = 2048;
    public static final int DEFAULT_MAX_NUM_TOKENS_CEILING = 2048;
    public static final int DEFAULT_MAX_NUM_TOKENS_FLOOR = 256;
<<<<<<< HEAD
    public static final Pattern BARE_QUESTION_PATTERN = Pattern.compile(
            "(?i)^(who|what|where|when|why|how|which|whom|whose|is|are|was|were|do|does|did|can|could|should|would|will|may|might)\\b.*[^.?!]$");
    public static final String SHORT_QUESTION_INSTRUCTION =
            "Answer directly and concisely in one or two sentences. Do not ask a clarification question. "
                    + "If a term is ambiguous, answer the most common meaning first and mention common alternatives briefly.\n"
                    + "Question: ";
=======
    public static final Pattern BARE_QUESTION_PATTERN = LiteRTPromptNormalizer.BARE_QUESTION_PATTERN;
    public static final String SHORT_QUESTION_INSTRUCTION = LiteRTPromptNormalizer.SHORT_QUESTION_INSTRUCTION;
>>>>>>> a76be94c5c9c0bf2db025bb19a6b57f61b2f34b2

    public static void generate(LiteRtRouteResolver.RouteResolution route, LiteRTRunArguments args) throws Exception {
        generate(route, args, System.out, System.err, null, "fast path");
    }

    public static void generate(
            LiteRtRouteResolver.RouteResolution route,
            LiteRTRunArguments args,
            PrintStream out,
            PrintStream err,
            LiteRTEngineCache<Engine> engineCache,
            String runnerName) throws Exception {
        Path modelPath = route.path();
        long startNanos = System.nanoTime();
        Files.createDirectories(cacheDir());
        Engine.Companion.setNativeMinLogSeverity(nativeLogSeverity());

        int engineMaxNumTokens = maxNumTokens(args);
        if (args.banner()) {
            LiteRtConsolePrinter.printRunHeader(modelPath, args, out);
        }
        long beforeEngineInitNanos = System.nanoTime();
        String requestedBackend = normalizedBackend(args.backend());
        try (LiteRTEngineLease<Engine> lease = engineCache == null
                ? openEngine(modelPath, requestedBackend, engineMaxNumTokens, true, false)
                : acquireCachedEngine(engineCache, modelPath, requestedBackend, engineMaxNumTokens)) {
            long afterEngineInitNanos = System.nanoTime();
            String warmSuffix = engineCache == null ? "" : ", warmEngine=" + lease.reused();
            if (args.banner()) {
                LiteRtConsolePrinter.printExecutionRoute(out, lease, runnerName);
                out.printf("Using official LiteRT-LM JVM %s for %s (backend=%s, speculativeDecoding=%s, engineMaxNumTokens=%d%s).%n",
                        runnerName,
                        modelPath.getFileName(),
                        lease.backendName(),
                        lease.speculativeDecoding(),
                        engineMaxNumTokens,
                        warmSuffix);
            }
            if (lease.fallbackReason() != null && args.banner()) {
                err.printf("LiteRT-LM GPU backend failed; using official CPU fallback instead: %s%n",
                        lease.fallbackReason());
            }

            LiteRTConversationExecutor.Result result = LiteRTConversationExecutor.execute(
                    lease.engine(),
                    promptForModel(args.prompt()),
                    args.topK(),
                    args.topP(),
                    args.temperature(),
                    args.maxTokens(),
                    timeout(),
                    "LiteRT-LM fast path timed out",
                    delta -> {
                        out.print(delta);
                        out.flush();
                    });
            lease.markPrewarmed(prewarmIterationCount());
            long endNanos = System.nanoTime();
            if (args.banner()) {
                LiteRtConsolePrinter.printFastRunStats(out,
                        result.streamUpdates(),
                        result.outputTokens(),
                        startNanos,
                        beforeEngineInitNanos,
                        afterEngineInitNanos,
                        result.conversationReadyNanos(),
                        result.firstChunkNanos(),
                        endNanos);
            }
            if (Boolean.getBoolean("aqli.litert.fast_run.profile")) {
                long first = result.firstChunkNanos();
                err.printf(Locale.ROOT,
                        "[Fast LiteRT-LM profile] routeResolve=%.3fs routeCacheHit=%s selectedArtifact=%s routeSource=%s cache+config=%.3fs engineInit=%.3fs conversation=%.3fs firstChunk=%.3fs total=%.3fs%n",
                        seconds(route.durationNanos()),
                        route.cacheHit(),
                        route.selectedArtifact(),
                        route.source(),
                        seconds(beforeEngineInitNanos - startNanos),
                        seconds(afterEngineInitNanos - beforeEngineInitNanos),
                        seconds(result.conversationReadyNanos() - afterEngineInitNanos),
                        first == 0L ? -1.0d : seconds(first - result.conversationReadyNanos()),
                        seconds(System.nanoTime() - startNanos));
            }
        }
    }


    public static LiteRTEngineLease<Engine> openEngine(
            Path modelPath,
            String requestedBackend,
            int engineMaxNumTokens,
            boolean closeOnClose,
            boolean reused) {
        boolean speculativeDecoding = speculativeDecodingEnabled(requestedBackend);
        ExperimentalFlags.INSTANCE.setEnableSpeculativeDecoding(speculativeDecoding);
        EngineConfig engineConfig = new EngineConfig(
                modelPath.toString(),
                backend(requestedBackend),
                null,
                null,
                engineMaxNumTokens,
                null,
                cacheDir().toString());

        try {
            return new LiteRTEngineLease<>(
                    initializeEngine(engineConfig),
                    backendName(requestedBackend),
                    speculativeDecoding,
                    null,
                    closeOnClose,
                    reused);
        } catch (Throwable gpuFailure) {
            if (!"gpu".equals(requestedBackend)
                    || !Boolean.parseBoolean(System.getProperty("aqli.litert.fast_run.cpu_fallback", "true"))) {
                throw gpuFailure;
            }
            String fallbackReason = summarize(gpuFailure);
            speculativeDecoding = speculativeDecodingEnabled("cpu");
            ExperimentalFlags.INSTANCE.setEnableSpeculativeDecoding(speculativeDecoding);
            EngineConfig cpuEngineConfig = new EngineConfig(
                    modelPath.toString(),
                    new Backend.CPU(),
                    null,
                    null,
                    engineMaxNumTokens,
                    null,
                    cacheDir().toString());
            return new LiteRTEngineLease<>(
                    initializeEngine(cpuEngineConfig),
                    "CPU",
                    speculativeDecoding,
                    fallbackReason,
                    closeOnClose,
                    reused);
        }
    }

    public static Path cacheDir() {
        String configured = System.getProperty("aqli.litert.lm_jvm_bridge.cache_dir");
        if (configured != null && !configured.isBlank()) {
            return Path.of(configured).toAbsolutePath();
        }
        return Path.of(System.getProperty("user.home"), ".aqli", "cache", "litert-lm-jvm").toAbsolutePath();
    }

    public static Engine initializeEngine(EngineConfig config) {
        Engine engine = new Engine(config);
        try {
            engine.initialize();
            return engine;
        } catch (Throwable failure) {
            try {
                engine.close();
            } catch (Throwable ignored) {
            }
            throw failure;
        }
    }

    public static LogSeverity nativeLogSeverity() {
        String configured = System.getProperty("aqli.litert.fast_run.native_log_severity", "ERROR");
        try {
            return LogSeverity.valueOf(configured.trim().toUpperCase(Locale.ROOT));
        } catch (Exception ignored) {
            return LogSeverity.ERROR;
        }
    }

    public static String metalAwareGpuBackendName() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        return os.contains("mac") ? "GPU/Metal" : "GPU";
    }

    public static Backend backend(String normalizedBackend) {
        return "cpu".equals(normalizedBackend) ? new Backend.CPU() : new Backend.GPU();
    }

    public static String backendName(String normalizedBackend) {
        return "cpu".equals(normalizedBackend) ? "CPU" : metalAwareGpuBackendName();
    }

    public static String normalizedBackend(String configured) {
        String normalized = configured == null ? "gpu" : configured.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "cpu" -> "cpu";
            case "gpu", "metal", "auto", "" -> "gpu";
            default -> "gpu";
        };
    }

    public static boolean speculativeDecodingEnabled(String normalizedBackend) {
        String configured = System.getProperty("aqli.litert.fast_run.speculative_decoding");
        if (configured != null && !configured.isBlank()) {
            return Boolean.parseBoolean(configured);
        }
        return "gpu".equals(normalizedBackend);
    }

    public static String summarize(Throwable throwable) {
        if (throwable == null) {
            return "unknown failure";
        }
        String message = throwable.getMessage();
        if (message == null || message.isBlank()) {
            message = throwable.getClass().getSimpleName();
        }
        return message.replace('\n', ' ').strip();
    }

    public static int maxNumTokens(LiteRTRunArguments args) {
        Integer configured = Integer.getInteger("aqli.litert.lm_jvm_bridge.max_num_tokens");
        if (configured != null && configured > 0) {
            return configured;
        }
        if (!dynamicEngineTokensEnabled()) {
            return DEFAULT_MAX_NUM_TOKENS;
        }
        return dynamicEngineTokenBudget(args.prompt(), args.maxTokens());
    }

    public static int dynamicEngineTokenBudget(String prompt, int maxTokens) {
        int requested = Math.max(1, maxTokens);
        int promptEstimate = approximateTokenCount(prompt);
        int dynamic = requested + promptEstimate + 64;
        int floor = Integer.getInteger("aqli.litert.fast_run.min_engine_tokens", DEFAULT_MAX_NUM_TOKENS_FLOOR);
        int ceiling = Integer.getInteger("aqli.litert.fast_run.max_engine_tokens", DEFAULT_MAX_NUM_TOKENS_CEILING);
        return Math.max(1, Math.min(Math.max(floor, dynamic), Math.max(floor, ceiling)));
    }

    public static boolean dynamicEngineTokensEnabled() {
        String configured = System.getProperty("aqli.litert.fast_run.dynamic_engine_tokens");
        return configured == null || configured.isBlank() || Boolean.parseBoolean(configured);
    }

    public static String promptForModel(String prompt) {
<<<<<<< HEAD
        if (prompt == null || !questionNormalizationEnabled()) {
            return prompt;
        }
        String stripped = prompt.strip();
        if (stripped.isEmpty() || !BARE_QUESTION_PATTERN.matcher(stripped).matches()) {
            return prompt;
        }
        return SHORT_QUESTION_INSTRUCTION + Character.toUpperCase(stripped.charAt(0)) + stripped.substring(1) + "?";
=======
        return LiteRTPromptNormalizer.normalize(prompt, questionNormalizationEnabled());
>>>>>>> a76be94c5c9c0bf2db025bb19a6b57f61b2f34b2
    }

    public static boolean questionNormalizationEnabled() {
        String configured = System.getProperty("aqli.litert.fast_run.normalize_short_questions");
        return configured == null || configured.isBlank() || Boolean.parseBoolean(configured);
    }

    public static Duration timeout() {
        return Duration.ofSeconds(Long.getLong("aqli.litert.lm_jvm_bridge.timeout_seconds", 180L));
    }

    public static double seconds(long nanos) {
        return nanos / 1_000_000_000.0d;
    }

    public static int approximateTokenCount(CharSequence text) {
        int tokens = 0;
        boolean inToken = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (Character.isWhitespace(ch)) {
                inToken = false;
            } else if (!inToken) {
                tokens++;
                inToken = true;
            }
        }
        return tokens;
    }

    public static String limitByApproximateTokens(String text, int maxTokens) {
        int tokens = 0;
        boolean inToken = false;
        int end = text.length();
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (Character.isWhitespace(ch)) {
                inToken = false;
            } else if (!inToken) {
                tokens++;
                inToken = true;
                if (tokens > maxTokens) {
                    end = i;
                    break;
                }
            }
        }
        return text.substring(0, end).stripTrailing();
    }


    public static void prewarmEngine(
            Path modelPath,
            LiteRTRunArguments args,
            PrintStream out,
            LiteRTEngineCache<Engine> engineCache) throws Exception {
        long startNanos = System.nanoTime();
        Files.createDirectories(cacheDir());
        Engine.Companion.setNativeMinLogSeverity(nativeLogSeverity());
        int engineMaxNumTokens = maxNumTokens(args);
        String requestedBackend = normalizedBackend(args.backend());
        try (LiteRTEngineLease<Engine> lease =
                     acquireCachedEngine(engineCache, modelPath, requestedBackend, engineMaxNumTokens)) {
            int decodeWarmupTokens = prewarmTokenCount();
            int targetWarmupIterations = prewarmIterationCount();
            int decodeWarmupIterations = 0;
            if (decodeWarmupTokens > 0) {
                decodeWarmupIterations = lease.remainingPrewarmIterations(targetWarmupIterations);
                for (int i = 0; i < decodeWarmupIterations; i++) {
                    warmConversation(lease, args, decodeWarmupTokens);
                }
            }
            lease.markPrewarmed(targetWarmupIterations);
            long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
            out.printf("Using official LiteRT-LM JVM daemon for %s (backend=%s, speculativeDecoding=%s, engineMaxNumTokens=%d, warmEngine=%s, decodeWarmupTokens=%d, decodeWarmupIterations=%d, warmupTargetIterations=%d).%n",
                    modelPath.getFileName(),
                    lease.backendName(),
                    lease.speculativeDecoding(),
                    engineMaxNumTokens,
                    lease.reused(),
                    decodeWarmupTokens,
                    decodeWarmupIterations,
                    targetWarmupIterations);
            out.printf("[LiteRT-LM daemon prewarm, Duration: %.2fs]%n", durationMs / 1000.0d);
        }
    }

    public static void warmConversation(
            LiteRTEngineLease<Engine> lease,
            LiteRTRunArguments args,
            int maxWarmupTokens) throws Exception {
        LiteRTConversationExecutor.execute(
                lease.engine(),
                promptForModel(args.prompt()),
                args.topK(),
                args.topP(),
                args.temperature(),
                maxWarmupTokens,
                timeout(),
                "LiteRT-LM prewarm timed out",
                null);
    }

    public static ConversationConfig daemonKeepAliveConversationConfig() {
        SamplerConfig sampler = new SamplerConfig(1, 1.0d, 0.0d, 0);
        return new ConversationConfig(
                null,
                List.of(),
                List.of(),
                sampler,
                false,
                null,
                Map.of());
    }

    public static boolean keepAliveConversationEnabled() {
        return Boolean.parseBoolean(System.getProperty("aqli.litert.fast_run.keepalive_conversation", "false"));
    }

    public static int prewarmTokenCount() {
        return Math.max(0, Integer.getInteger("aqli.litert.fast_run.prewarm_tokens", 0));
    }

    public static int prewarmIterationCount() {
        return Math.max(1, Integer.getInteger("aqli.litert.fast_run.prewarm_iterations", 3));
    }


    public static LiteRTEngineLease<Engine> acquireCachedEngine(
            LiteRTEngineCache<Engine> engineCache,
            Path modelPath,
            String requestedBackend,
            int engineMaxNumTokens) {
        String key = engineCacheKey(modelPath, requestedBackend, engineMaxNumTokens);
        String label = engineCacheLabel(modelPath, requestedBackend, engineMaxNumTokens);
        try {
            LiteRTEngineLease<Engine> lease = engineCache.acquire(key, () -> {
                LiteRtDaemonClientSupport.daemonLog("engine cache miss %s", label);
                LiteRTEngineLease<Engine> created =
                        openEngine(modelPath, requestedBackend, engineMaxNumTokens, false, false);
                attachKeepAliveConversation(created);
                LiteRtDaemonClientSupport.daemonLog("engine cache stored %s resolvedBackend=%s speculativeDecoding=%s",
                        label,
                        created.backendName(),
                        created.speculativeDecoding());
                return created;
            });
            if (lease.reused()) {
                LiteRtDaemonClientSupport.daemonLog("engine cache hit %s", label);
            }
            return lease;
        } catch (Throwable throwable) {
            LiteRtDaemonClientSupport.daemonLog("engine cache open failed %s reason=%s", label, summarize(throwable));
            throw throwable;
        }
    }

    public static void attachKeepAliveConversation(LiteRTEngineLease<Engine> lease) {
        if (!keepAliveConversationEnabled()) {
            return;
        }
        try {
            lease.attachKeepAlive(lease.engine().createConversation(daemonKeepAliveConversationConfig()));
            LiteRtDaemonClientSupport.daemonLog("engine keepalive conversation opened backend=%s", lease.backendName());
        } catch (Throwable throwable) {
            LiteRtDaemonClientSupport.daemonLog("engine keepalive conversation unavailable backend=%s reason=%s",
                    lease.backendName(),
                    summarize(throwable));
        }
    }


    public static String engineCacheKey(Path modelPath, String requestedBackend, int engineMaxNumTokens) {
        return modelPath.toAbsolutePath().normalize()
                + "|" + requestedBackend
                + "|" + engineMaxNumTokens
                + "|" + cacheDir()
                + "|" + System.getProperty("aqli.litert.fast_run.speculative_decoding", "");
    }

    public static String engineCacheLabel(Path modelPath, String requestedBackend, int engineMaxNumTokens) {
        return "model=" + modelPath.getFileName()
                + " backend=" + requestedBackend
                + " engineMaxNumTokens=" + engineMaxNumTokens
                + " cacheHash=" + Integer.toHexString(cacheDir().hashCode())
                + " spec=" + System.getProperty("aqli.litert.fast_run.speculative_decoding", "");
    }

}
