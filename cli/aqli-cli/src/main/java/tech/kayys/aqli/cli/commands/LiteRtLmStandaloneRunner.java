package tech.kayys.aqli.cli.commands;

import com.google.ai.edge.litertlm.Engine;
import tech.kayys.aqli.cli.commands.litert.LiteRtConsolePrinter;
import tech.kayys.aqli.cli.commands.litert.LiteRtDaemonClientSupport;
import tech.kayys.aqli.cli.commands.litert.LiteRtEngineExecutionSupport;
import tech.kayys.aqli.cli.commands.litert.LiteRtRouteResolver;
import tech.kayys.aqli.provider.litert.LiteRTEngineLease;
import tech.kayys.aqli.provider.litert.LiteRTRunArguments;

import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Tiny LiteRT-LM text runner used by the local macOS shim for simple
 * {@code aqli run} calls.
 *
 * <p>The full Quarkus CLI is still the source of truth for general commands.
 * This entrypoint intentionally supports only local text LiteRT-LM inference so
 * short prompts do not pay the whole CLI/SDK startup tax.</p>
 */
public final class LiteRtLmStandaloneRunner {
    private static final int FALLBACK_TO_FULL_CLI = StandaloneRunProtocol.FALLBACK_TO_FULL_CLI;

    static {
        try {
            java.util.logging.Logger rootLogger = java.util.logging.LogManager.getLogManager().getLogger("");
            if (rootLogger != null) {
                rootLogger.setLevel(java.util.logging.Level.WARNING);
                for (java.util.logging.Handler h : rootLogger.getHandlers()) {
                    h.setLevel(java.util.logging.Level.WARNING);
                }
            }
            java.util.logging.Logger.getLogger("io.opentelemetry").setLevel(java.util.logging.Level.WARNING);
            java.util.logging.Logger.getLogger("io.opentelemetry.api.GlobalOpenTelemetry")
                    .setLevel(java.util.logging.Level.WARNING);
            java.util.logging.Logger.getLogger("tech.kayys.aljabr").setLevel(java.util.logging.Level.WARNING);
        } catch (Throwable ignored) {
        }
    }

    private LiteRtLmStandaloneRunner() {
    }

    public static void main(String[] args) {
        for (String a : args) {
            if ("-v".equals(a) || "--verbose".equals(a)) {
                System.setProperty("aqli.verbose", "true");
                break;
            }
        }
        if (args.length > 0 && "__daemon".equals(args[0])) {
            System.exit(LiteRtDaemonClientSupport.runDaemon());
            return;
        }
        if (args.length > 0 && "__daemon-stop".equals(args[0])) {
            System.exit(LiteRtDaemonClientSupport.stopDaemon());
            return;
        }
        if (args.length > 0 && isPrewarmCommand(args[0])) {
            System.exit(prewarm(args));
            return;
        }
        int status = run(args);
        if (status != 0) {
            System.exit(status);
        }
    }

    static int run(String[] args) {
        try {
            LiteRTRunArguments parsed = LiteRTRunArguments.parse(
                    args, System.getProperty("aqli.litert.fast_run.backend", "gpu"));
            if (!parsed.isSupportedRequest()) {
                return FALLBACK_TO_FULL_CLI;
            }
            if (LiteRtDaemonClientSupport.daemonEnabled()) {
                OptionalInt daemonStatus = LiteRtDaemonClientSupport.requestExistingDaemon(args);
                if (daemonStatus.isPresent()) {
                    return daemonStatus.getAsInt();
                }
            }
            Optional<RouteResolution> route = resolveLiteRtLmRoute(parsed);
            if (route.isEmpty()) {
                return FALLBACK_TO_FULL_CLI;
            }
            if (LiteRtDaemonClientSupport.daemonEnabled()) {
                OptionalInt daemonStatus = LiteRtDaemonClientSupport.requestDaemon(args);
                if (daemonStatus.isPresent()) {
                    return daemonStatus.getAsInt();
                }
            }
            LiteRtEngineExecutionSupport.generate(
                    new LiteRtRouteResolver.RouteResolution(
                            route.get().path(),
                            route.get().source(),
                            route.get().cacheHit(),
                            route.get().selectedArtifact(),
                            route.get().durationNanos()),
                    parsed);
            return 0;
        } catch (Throwable throwable) {
            if (Boolean.getBoolean("aqli.litert.fast_run.debug")) {
                throwable.printStackTrace(System.err);
            }
            return FALLBACK_TO_FULL_CLI;
        }
    }

    static int prewarm(String[] args) {
        try {
            if (isHelpRequest(args)) {
                LiteRtConsolePrinter.printPrewarmUsage(System.out);
                return 0;
            }
            String[] runArgs = prewarmRunArgs(args);
            LiteRTRunArguments parsed = LiteRTRunArguments.parse(
                    runArgs, System.getProperty("aqli.litert.fast_run.backend", "gpu"));
            if (!parsed.isSupportedRequest()) {
                LiteRtConsolePrinter.printPrewarmUsage(System.err);
                return 2;
            }
            if (resolveLiteRtLmRoute(parsed).isEmpty()) {
                System.err.println("LiteRT-LM daemon prewarm could not resolve a .litertlm model.");
                return 2;
            }
            OptionalInt status = LiteRtDaemonClientSupport.requestDaemonPrewarm(runArgs);
            return status.orElse(2);
        } catch (Throwable throwable) {
            System.err.println("LiteRT-LM daemon prewarm failed: " + LiteRtEngineExecutionSupport.summarize(throwable));
            if (Boolean.getBoolean("aqli.litert.fast_run.debug")) {
                throwable.printStackTrace(System.err);
            }
            return 2;
        }
    }

    private static boolean isHelpRequest(String[] args) {
        for (String arg : args) {
            if ("-h".equals(arg) || "--help".equals(arg)) {
                return true;
            }
        }
        return false;
    }

    static String[] prewarmRunArgs(String[] args) {
        List<String> normalized = new ArrayList<>();
        int startIndex = 0;
        if (args.length > 0 && ("run".equals(args[0]) || isPrewarmCommand(args[0]))) {
            startIndex = 1;
        }
        normalized.add("run");
        boolean hasPrompt = false;
        boolean hasMaxTokens = false;
        boolean hasProvider = false;
        for (int i = startIndex; i < args.length; i++) {
            String arg = args[i];
            normalized.add(arg);
            String option = arg;
            int eq = arg.indexOf('=');
            if (arg.startsWith("--") && eq > 0) {
                option = arg.substring(0, eq);
            }
            if (option.equals("--prompt") || option.equals("-p")) {
                hasPrompt = true;
            } else if (option.equals("--max-tokens")) {
                hasMaxTokens = true;
            } else if (option.equals("--provider")) {
                hasProvider = true;
            }
        }
        if (!hasPrompt) {
            normalized.add("--prompt");
            normalized.add(LiteRtRouteResolver.firstNonBlank(
                    System.getProperty("aqli.litert.fast_run.prewarm_prompt"),
                    System.getenv("AQLI_LITERT_FAST_PREWARM_PROMPT"),
                    "where is jakarta"));
        }
        if (!hasMaxTokens) {
            normalized.add("--max-tokens");
            normalized.add(LiteRtRouteResolver.firstNonBlank(
                    System.getProperty("aqli.litert.fast_run.prewarm_context_tokens"),
                    System.getenv("AQLI_LITERT_FAST_PREWARM_CONTEXT_TOKENS"),
                    "10"));
        }
        if (!hasProvider) {
            normalized.add("--provider");
            normalized.add("litert");
        }
        return normalized.toArray(String[]::new);
    }

    private static boolean isPrewarmCommand(String arg) {
        return "__litert-daemon-prewarm".equals(arg)
                || "prewarm".equals(arg)
                || "warmup".equals(arg);
    }

    // ── Forwarding delegates for tests and sibling resolvers ─────────────────

    static Optional<Path> resolveLiteRtLmModel(LiteRTRunArguments args) {
        return LiteRtRouteResolver.resolveLiteRtLmModel(args);
    }

    static Optional<Path> resolveIndexedLiteRtModelPath(String ref) {
        return LiteRtRouteResolver.resolveIndexedLiteRtModelPath(ref);
    }

    static Optional<Path> findIndexedLiteRtModelPath(String modelId) {
        return LiteRtRouteResolver.findIndexedLiteRtModelPath(modelId);
    }

    static boolean equivalentLiteRtFastPathEnabled() {
        return LiteRtRouteResolver.equivalentLiteRtFastPathEnabled();
    }

    static String canonicalModelKey(String value) {
        return LiteRtRouteResolver.canonicalModelKey(value);
    }

    static Optional<RouteResolution> resolveLiteRtLmRoute(LiteRTRunArguments args) {
        return LiteRtRouteResolver.resolveLiteRtLmRoute(args).map(RouteResolution::from);
    }

    static record RouteResolution(
            Path path,
            String source,
            boolean cacheHit,
            String selectedArtifact,
            long durationNanos) {
        static RouteResolution from(LiteRtRouteResolver.RouteResolution r) {
            return new RouteResolution(
                    r.path(), r.source(), r.cacheHit(), r.selectedArtifact(), r.durationNanos());
        }
    }

    static final class RouteResolutionCache {
        private final LiteRtRouteResolver.RouteResolutionCache delegate =
                new LiteRtRouteResolver.RouteResolutionCache();

        Optional<RouteResolution> resolve(LiteRTRunArguments args) {
            return delegate.resolve(args).map(RouteResolution::from);
        }

        int size() {
            return delegate.size();
        }
    }

    static void printFastRunStats(
            PrintStream out,
            int streamUpdates,
            int outputTokens,
            long startNanos,
            long beforeEngineInitNanos,
            long afterEngineInitNanos,
            long afterConversationCreateNanos,
            long firstChunkNanos,
            long endNanos) {
        LiteRtConsolePrinter.printFastRunStats(
                out, streamUpdates, outputTokens, startNanos,
                beforeEngineInitNanos, afterEngineInitNanos,
                afterConversationCreateNanos, firstChunkNanos, endNanos);
    }

    static void printRunHeader(Path modelPath, LiteRTRunArguments args, PrintStream out) {
        LiteRtConsolePrinter.printRunHeader(modelPath, args, out);
    }

    static void printExecutionRoute(PrintStream out, LiteRTEngineLease<Engine> lease, String runnerName) {
        LiteRtConsolePrinter.printExecutionRoute(out, lease, runnerName);
    }

    static String liteRtModelFormat(Path modelPath) {
        return LiteRtConsolePrinter.liteRtModelFormat(modelPath);
    }

    static String executionRouteLine(String backendName, String runnerName) {
        return LiteRtConsolePrinter.executionRouteLine(backendName, runnerName);
    }

    static int dynamicEngineTokenBudget(String prompt, int maxTokens) {
        return LiteRtEngineExecutionSupport.dynamicEngineTokenBudget(prompt, maxTokens);
    }

    static boolean dynamicEngineTokensEnabled() {
        return LiteRtEngineExecutionSupport.dynamicEngineTokensEnabled();
    }

    static String promptForModel(String prompt) {
        return LiteRtEngineExecutionSupport.promptForModel(prompt);
    }

    static boolean questionNormalizationEnabled() {
        return LiteRtEngineExecutionSupport.questionNormalizationEnabled();
    }

    static String daemonLauncherMode() {
        return LiteRtDaemonClientSupport.daemonLauncherMode();
    }

    static boolean keepAliveConversationEnabled() {
        return LiteRtEngineExecutionSupport.keepAliveConversationEnabled();
    }

    static int prewarmTokenCount() {
        return LiteRtEngineExecutionSupport.prewarmTokenCount();
    }

    static int prewarmIterationCount() {
        return LiteRtEngineExecutionSupport.prewarmIterationCount();
    }

    static boolean isDaemonProcessAlive(long pid) {
        return LiteRtDaemonClientSupport.isDaemonProcessAlive(pid);
    }

    static boolean staleDaemonForceKill() {
        return LiteRtDaemonClientSupport.staleDaemonForceKill();
    }

    static long staleDaemonKillWaitMillis() {
        return LiteRtDaemonClientSupport.staleDaemonKillWaitMillis();
    }

    static boolean strictDaemonKey() {
        return LiteRtDaemonClientSupport.strictDaemonKey();
    }

    static boolean verifyDaemonPid() {
        return LiteRtDaemonClientSupport.verifyDaemonPid();
    }

    static long daemonRequestRetryMillis() {
        return LiteRtDaemonClientSupport.daemonRequestRetryMillis();
    }

    static long daemonRequestRetrySleepMillis() {
        return LiteRtDaemonClientSupport.daemonRequestRetrySleepMillis();
    }

    static boolean daemonRouteCacheEnabled() {
        return LiteRtRouteResolver.daemonRouteCacheEnabled();
    }
}
