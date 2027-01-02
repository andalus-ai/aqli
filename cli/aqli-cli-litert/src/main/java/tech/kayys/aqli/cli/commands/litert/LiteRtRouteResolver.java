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
import tech.kayys.aqli.safetensor.engine.route.DirectSafetensorRoutePolicy;

/**
 * Resolves and caches local LiteRT-LM model routes from explicit paths or the local model index.
 */
public final class LiteRtRouteResolver {

    private LiteRtRouteResolver() {
    }

    public static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    public static Optional<Path> resolveLiteRtLmModel(LiteRTRunArguments args) {
        return resolveLiteRtLmRoute(args).map(RouteResolution::path);
    }

    /**
     * Resolves a model-index reference to a runnable LiteRT-LM artifact.
     * The runtime resolver owns format matching; the CLI supplies its index
     * location and the existing equivalent-artifact preference.
     */
    public static Optional<Path> resolveIndexedLiteRtModelPath(String ref) {
        if (ref == null || ref.isBlank()) {
            return Optional.empty();
        }
        return new LiteRTRouteResolver()
                .resolve(null, ref, modelIndexPath(), equivalentLiteRtFastPathEnabled())
                .map(LiteRTRouteResolver.RouteMatch::path);
    }

    public static Optional<Path> findIndexedLiteRtModelPath(String modelId) {
        return new LiteRTRouteResolver()
                .resolve(null, modelId, modelIndexPath(), equivalentLiteRtFastPathEnabled())
                .map(match -> match.path());
    }

    public static boolean equivalentLiteRtFastPathEnabled() {
        String configured = System.getProperty("aqli.litert.fast_run.auto_equivalent");
        return configured == null || configured.isBlank() || Boolean.parseBoolean(configured);
    }

    public static String canonicalModelKey(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String leaf = lastPathSegment(value)
                .replace("__", "/")
                .replace('\\', '/')
                .toLowerCase(Locale.ROOT);
        int slash = leaf.lastIndexOf('/');
        if (slash >= 0 && slash + 1 < leaf.length()) {
            leaf = leaf.substring(slash + 1);
        }
        leaf = leaf
                .replaceAll("\\.(litertlm|litert|tflite|tfl|task|gguf|safetensors?|bin)$", "")
                .replaceAll("(?i)(-?litert-?lm|-?litertlm|-?tflite|-?safetensors?|\\.safetensors?)$", "");
        StringBuilder key = new StringBuilder();
        for (String token : leaf.split("[^a-z0-9]+")) {
            if (!token.isBlank() && !isCanonicalNoiseToken(token)) {
                key.append(token);
            }
        }
        return key.toString();
    }

    public static String lastPathSegment(String value) {
        String normalized = value == null ? "" : value.replace('\\', '/');
        int slash = normalized.lastIndexOf('/');
        return slash >= 0 && slash + 1 < normalized.length()
                ? normalized.substring(slash + 1)
                : normalized;
    }

    public static boolean isCanonicalNoiseToken(String token) {
        return switch (token) {
            case "google", "litert", "community", "lm", "gguf", "safetensor", "safetensors",
                    "qat", "mobile", "transformers",
                    "q4", "q5", "q6", "q8", "k", "m", "f16", "fp16", "bf16" -> true;
            default -> false;
        };
    }

    public static Optional<RouteResolution> resolveLiteRtLmRoute(LiteRTRunArguments args) {
        long startNanos = System.nanoTime();
        Optional<RouteMatch> match = resolveLiteRtLmRouteMatch(args);
        long durationNanos = System.nanoTime() - startNanos;
        return match.map(found -> new RouteResolution(
                found.path(),
                found.source(),
                found.cacheHit(),
                LiteRtConsolePrinter.liteRtModelFormat(found.path()),
                durationNanos));
    }

    public static Optional<RouteMatch> resolveLiteRtLmRouteMatch(LiteRTRunArguments args) {
        Optional<RouteMatch> resolved = new LiteRTRouteResolver()
                .resolve(
                        args.modelFile(),
                        args.model(),
                        modelIndexPath(),
                        equivalentLiteRtFastPathEnabled())
                .map(match -> new RouteMatch(match.path(), match.source(), match.cacheHit()));
        if (resolved.isPresent() || args.model() == null) {
            return resolved;
        }

        // Preserve AQLI's legacy index and cached Gemma alternate-runtime fallback.
        // These policies depend on the CLI-owned LocalModelIndex and route policy.
        try {
            Optional<LocalModelIndex.Entry> indexed = LocalModelIndex.find(args.model());
            if (indexed.isPresent()
                    && isLiteRtIndexEntry(indexed.get())
                    && indexed.get().path != null
                    && !indexed.get().path.isBlank()) {
                return findLiteRtLmFromExplicitPath(Path.of(indexed.get().path))
                        .map(path -> new RouteMatch(path, "local-index-litert", true));
            }
            if (indexed.isPresent()
                    && isSafetensorIndexEntry(indexed.get())
                    && indexed.get().path != null
                    && !indexed.get().path.isBlank()) {
                Optional<Path> cachedGemma4LiteRt = findCachedGemma4LiteRtModelPath(indexed.get().path);
                if (cachedGemma4LiteRt.isPresent()) {
                    return Optional.of(new RouteMatch(
                            cachedGemma4LiteRt.get(),
                            "cached-gemma4-litert",
                            true));
                }
            }
        } catch (Throwable ignored) {
            // Full CLI has the complete resolver if the lightweight index read fails.
        }
        return Optional.empty();
    }

    public static record RouteResolution(
            Path path,
            String source,
            boolean cacheHit,
            String selectedArtifact,
            long durationNanos) {

        public RouteResolution withDurationNanos(long durationNanos) {
            return new RouteResolution(path, source, cacheHit, selectedArtifact, durationNanos);
        }
    }

    public static record RouteMatch(
            Path path,
            String source,
            boolean cacheHit) {
    }

    public static boolean isLiteRtFormat(String format) {
        if (format == null || format.isBlank()) return false;
        return switch (format.trim().toLowerCase(Locale.ROOT)) {
            case "litert", "litertlm", "tflite", "tfl", "task" -> true;
            default -> false;
        };
    }

    public static boolean isLiteRtPathString(String path) {
        return path != null && path.replace("\\", "/").toLowerCase(Locale.ROOT).endsWith(".litertlm");
    }

    public static boolean isLiteRtIndexEntry(LocalModelIndex.Entry entry) {
        if (entry == null) {
            return false;
        }
        if (isLiteRtFormat(entry.format)) {
            return true;
        }
        return entry.path != null && isLiteRtPathString(entry.path);
    }

    public static boolean isSafetensorIndexEntry(LocalModelIndex.Entry entry) {
        if (entry == null) {
            return false;
        }
        String format = entry.format == null ? "" : entry.format.trim().toLowerCase(Locale.ROOT);
        if (format.equals("safetensor") || format.equals("safetensors")) {
            return true;
        }
        String path = entry.path == null ? "" : entry.path.trim().toLowerCase(Locale.ROOT);
        return path.endsWith(".safetensors") || path.contains("/safetensors/");
    }

    public static Optional<Path> findCachedGemma4LiteRtModelPath(String safetensorPath) {
        DirectSafetensorRoutePolicy.AlternateRuntimeSelection selection =
                DirectSafetensorRoutePolicy.selectCachedGemma4MobileQatLiteRtAlternateRuntime(
                        "safetensor",
                        safetensorPath,
                        safetensorPath,
                        false,
                        true);
        if (!selection.selected() || selection.localPath() == null || selection.localPath().isBlank()) {
            return Optional.empty();
        }
        return findLiteRtLmFromExplicitPath(Path.of(selection.localPath()));
    }

    public static Optional<Path> findLiteRtLmFromExplicitPath(Path path) {
        return new LiteRTRouteResolver().resolveArtifact(path);
    }


    public static final class RouteResolutionCache {
        private final Map<String, RouteResolution> routes = new HashMap<>();
        private String modelIndexFingerprint = "";

        public synchronized Optional<RouteResolution> resolve(LiteRTRunArguments args) {
            if (!daemonRouteCacheEnabled()) {
                return resolveLiteRtLmRoute(args);
            }
            long startNanos = System.nanoTime();
            String currentIndexFingerprint = modelIndexFingerprint();
            if (!currentIndexFingerprint.equals(modelIndexFingerprint)) {
                routes.clear();
                modelIndexFingerprint = currentIndexFingerprint;
                LiteRtDaemonClientSupport.daemonLog("route cache cleared after model index change");
            }
            String key = routeCacheKey(args, currentIndexFingerprint);
            RouteResolution cached = routes.get(key);
            if (cached != null && routeStillAvailable(cached)) {
                LiteRtDaemonClientSupport.daemonLog("route cache hit source=%s artifact=%s path=%s",
                        cached.source(),
                        cached.selectedArtifact(),
                        cached.path().getFileName());
                return Optional.of(cached.withDurationNanos(System.nanoTime() - startNanos));
            }
            if (cached != null) {
                routes.remove(key);
                LiteRtDaemonClientSupport.daemonLog("route cache evicted stale path=%s", cached.path().getFileName());
            }
            Optional<RouteResolution> resolved = resolveLiteRtLmRoute(args);
            resolved.ifPresent(route -> {
                routes.put(key, route);
                LiteRtDaemonClientSupport.daemonLog("route cache stored source=%s artifact=%s path=%s",
                        route.source(),
                        route.selectedArtifact(),
                        route.path().getFileName());
            });
            return resolved;
        }

        public synchronized int size() {
            return routes.size();
        }
    }


    public static boolean daemonRouteCacheEnabled() {
        return Boolean.parseBoolean(System.getProperty("aqli.litert.fast_run.daemon_route_cache", "true"));
    }

    public static boolean routeStillAvailable(RouteResolution route) {
        return route != null && route.path() != null && Files.isRegularFile(route.path());
    }

    public static String routeCacheKey(LiteRTRunArguments args, String indexFingerprint) {
        return "model=" + nullToEmpty(args.model())
                + "|modelFile=" + nullToEmpty(args.modelFile())
                + "|cwd=" + Path.of("").toAbsolutePath().normalize()
                + "|home=" + System.getProperty("user.home", "")
                + "|autoEquivalent=" + equivalentLiteRtFastPathEnabled()
                + "|index=" + indexFingerprint;
    }

    public static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    public static Path modelIndexPath() {
        return Path.of(System.getProperty("user.home"), ".aqli", "models", "index.json");
    }

    public static String modelIndexFingerprint() {
        Path indexPath = modelIndexPath();
        try {
            Path normalized = indexPath.toAbsolutePath().normalize();
            if (Files.isRegularFile(normalized)) {
                return normalized + "|size=" + Files.size(normalized)
                        + "|mtime=" + Files.getLastModifiedTime(normalized).toMillis();
            }
            return normalized + "|missing";
        } catch (Exception ignored) {
            return indexPath.toString() + "|unknown";
        }
    }

}
