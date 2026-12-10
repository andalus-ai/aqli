package tech.kayys.aqli.cli.commands.litert;

import tech.kayys.aqli.provider.litert.LiteRTRunArguments;
import tech.kayys.aqli.provider.litert.LiteRTRouteResolver;
import tech.kayys.aqli.provider.litert.LiteRTDaemonProtocol;
import tech.kayys.aqli.provider.litert.LiteRTConversationExecutor;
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
 * Manages the LiteRT-LM background daemon lifecycle, IPC protocol, and stale-process cleanup.
 */
public final class LiteRtDaemonClientSupport {

    private LiteRtDaemonClientSupport() {
    }

    public static boolean daemonEnabled() {
        return Boolean.parseBoolean(System.getProperty("aqli.litert.fast_run.daemon", "false"));
    }

    public static OptionalInt requestExistingDaemon(String[] rawArgs) {
        return sendDaemonRequestWithRetries(LiteRTDaemonProtocol.RUN_MAGIC, rawArgs, daemonRequestRetryMillis());
    }

    public static OptionalInt requestDaemon(String[] rawArgs) {
        OptionalInt status = requestExistingDaemon(rawArgs);
        if (status.isPresent()) {
            return status;
        }
        if (!startDaemon()) {
            return OptionalInt.empty();
        }
        return sendDaemonRequestWithRetries(LiteRTDaemonProtocol.RUN_MAGIC, rawArgs, daemonStartTimeoutMillis());
    }

    public static OptionalInt requestDaemonPrewarm(String[] rawArgs) {
        OptionalInt status = sendDaemonRequestWithRetries(LiteRTDaemonProtocol.PREWARM_MAGIC, rawArgs, daemonRequestRetryMillis());
        if (status.isPresent()) {
            return status;
        }
        if (!startDaemon()) {
            return OptionalInt.empty();
        }
        return sendDaemonRequestWithRetries(LiteRTDaemonProtocol.PREWARM_MAGIC, rawArgs, daemonStartTimeoutMillis());
    }

    public static OptionalInt sendDaemonRequestWithRetries(String magic, String[] rawArgs, long retryMillis) {
        long deadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(Math.max(0L, retryMillis));
        while (true) {
            OptionalInt status = sendDaemonRequest(magic, rawArgs);
            if (status.isPresent()) {
                return status;
            }
            if (readDaemonInfo().isEmpty() || System.nanoTime() >= deadlineNanos) {
                return OptionalInt.empty();
            }
            try {
                Thread.sleep(daemonRequestRetrySleepMillis());
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return OptionalInt.empty();
            }
        }
    }

    public static OptionalInt sendDaemonRequest(String magic, String[] rawArgs) {
        OptionalInt port = readDaemonPort();
        if (port.isEmpty()) {
            return OptionalInt.empty();
        }
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port.getAsInt()),
                    daemonConnectTimeoutMillis());
            socket.setSoTimeout((int) LiteRtEngineExecutionSupport.timeout().toMillis());
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            DataInputStream in = new DataInputStream(socket.getInputStream());
            LiteRTDaemonProtocol.writeString(out, magic);
            out.writeInt(rawArgs.length);
            for (String arg : rawArgs) {
                LiteRTDaemonProtocol.writeString(out, arg);
            }
            out.flush();
            while (true) {
                int channel = in.read();
                if (channel < 0) {
                    return OptionalInt.empty();
                }
                int length = in.readInt();
                if (channel == 0) {
                    return OptionalInt.of(length);
                }
                byte[] payload = in.readNBytes(length);
                PrintStream target = channel == 2 ? System.err : System.out;
                target.write(payload);
                target.flush();
            }
        } catch (ConnectException ignored) {
            deleteDaemonPortFile();
            return OptionalInt.empty();
        } catch (Exception e) {
            if (Boolean.getBoolean("aqli.litert.fast_run.debug")) {
                System.err.println("LiteRT-LM daemon request failed: " + LiteRtEngineExecutionSupport.summarize(e));
            }
            return OptionalInt.empty();
        }
    }

    public static boolean startDaemon() {
        deleteDaemonPortFile();
        try {
            Files.createDirectories(daemonRunDir());
            Files.createDirectories(daemonLogFile().getParent());
            List<String> command = new ArrayList<>();
            command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
            command.add("-Xmx" + System.getProperty("aqli.litert.fast_run.daemon_heap",
                    System.getProperty("aqli.litert.fast_run.heap", "8g")));
            command.add("-XX:MaxDirectMemorySize=" + System.getProperty("aqli.litert.fast_run.daemon_direct_memory", "24g"));
            addDaemonCrashDiagnostics(command);
            command.add("--enable-preview");
            command.add("--add-modules");
            command.add("jdk.incubator.vector");
            command.add("--enable-native-access=ALL-UNNAMED");
            copyAqliSystemProperties(command);
            command.add("-Djava.library.path=" + System.getProperty("java.library.path", ""));
            command.add("-cp");
            command.add(System.getProperty("java.class.path"));
            command.add(LiteRtLmStandaloneRunner.class.getName());
            command.add("__daemon");

            if (!startDetachedDaemon(command)) {
                return false;
            }
            long deadlineNanos = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(daemonStartTimeoutMillis());
            while (System.nanoTime() < deadlineNanos) {
                OptionalInt port = readDaemonPort();
                if (port.isPresent()) {
                    return true;
                }
                Thread.sleep(100L);
            }
            return readDaemonPort().isPresent();
        } catch (Exception e) {
            if (Boolean.getBoolean("aqli.litert.fast_run.debug")) {
                System.err.println("LiteRT-LM daemon failed to start: " + LiteRtEngineExecutionSupport.summarize(e));
            }
            return false;
        }
    }

    public static void addDaemonCrashDiagnostics(List<String> command) {
        String defaultErrorFile = daemonLogFile().getParent()
                .resolve("litert-fast-daemon-hs_err_pid%p.log")
                .toString();
        command.add("-XX:ErrorFile=" + System.getProperty(
                "aqli.litert.fast_run.daemon_error_file",
                defaultErrorFile));
        if (Boolean.parseBoolean(System.getProperty("aqli.litert.fast_run.daemon_signal_log", "false"))) {
            String defaultSignalLog = daemonLogFile().getParent()
                    .resolve("litert-fast-daemon-signal-%p.log")
                    .toString();
            command.add("-Xlog:os+signal=info:file=" + System.getProperty(
                    "aqli.litert.fast_run.daemon_signal_log_file",
                    defaultSignalLog)
                    + ":time,uptime,level,tags");
        }
    }

    public static boolean startDetachedDaemon(List<String> command) throws IOException, InterruptedException {
        String launcher = daemonLauncherMode();
        if (Boolean.getBoolean("aqli.litert.fast_run.debug")) {
            System.err.println("LiteRT-LM daemon launcher: " + launcher);
        }
        if (launcher.equals("launchctl")) {
            return isMacOs() && startDetachedDaemonWithLaunchctl(command);
        }
        if (launcher.equals("auto") && isMacOs() && startDetachedDaemonWithLaunchctl(command)) {
            return true;
        }
        return startDetachedDaemonWithNohup(command);
    }

    public static String daemonLauncherMode() {
        String launcher = System.getProperty("aqli.litert.fast_run.daemon_launcher", "auto")
                .trim()
                .toLowerCase(Locale.ROOT);
        return switch (launcher) {
            case "auto", "launchctl", "nohup" -> launcher;
            default -> "nohup";
        };
    }

    public static boolean startDetachedDaemonWithLaunchctl(List<String> command) throws IOException, InterruptedException {
        String launchctl = "/bin/launchctl";
        if (!Files.isExecutable(Path.of(launchctl))) {
            return false;
        }
        removeLaunchctlDaemon();
        String shellCommand = daemonShellCommand(command, false);
        Process launcher = new ProcessBuilder(
                launchctl,
                "submit",
                "-l",
                launchctlLabel(),
                "--",
                "/bin/sh",
                "-c",
                shellCommand)
                .redirectOutput(ProcessBuilder.Redirect.appendTo(daemonLogFile().toFile()))
                .redirectError(ProcessBuilder.Redirect.appendTo(daemonLogFile().toFile()))
                .start();
        if (!launcher.waitFor(3, TimeUnit.SECONDS)) {
            return true;
        }
        boolean launched = launcher.exitValue() == 0;
        if (!launched && Boolean.getBoolean("aqli.litert.fast_run.debug")) {
            System.err.println("LiteRT-LM launchctl daemon submit failed; falling back to nohup");
        }
        return launched;
    }

    public static boolean startDetachedDaemonWithNohup(List<String> command) throws IOException, InterruptedException {
        Process launcher = new ProcessBuilder("/bin/sh", "-c", daemonShellCommand(command, true)).start();
        launcher.waitFor(2, TimeUnit.SECONDS);
        return true;
    }

    public static String daemonShellCommand(List<String> command, boolean useNohup) {
        String home = System.getProperty("user.home");
        StringBuilder shellCommand = new StringBuilder();
        shellCommand.append("export DYLD_LIBRARY_PATH=")
                .append(shellQuote(home + "/.aqli/libs"))
                .append("${DYLD_LIBRARY_PATH:+:$DYLD_LIBRARY_PATH}; ");
        shellCommand.append("export DYLD_FALLBACK_LIBRARY_PATH=")
                .append(shellQuote(home + "/.aqli/libs"))
                .append("${DYLD_FALLBACK_LIBRARY_PATH:+:$DYLD_FALLBACK_LIBRARY_PATH}; ");
        if (useNohup) {
            shellCommand.append("nohup ");
        } else {
            shellCommand.append("exec ");
        }
        for (int i = 0; i < command.size(); i++) {
            if (i > 0 || useNohup) {
                shellCommand.append(' ');
            }
            shellCommand.append(shellQuote(command.get(i)));
        }
        shellCommand.append(" >> ").append(shellQuote(daemonLogFile().toString()))
                .append(" 2>&1 < /dev/null");
        if (useNohup) {
            shellCommand.append(" &");
        }
        return shellCommand.toString();
    }

    public static boolean isMacOs() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
    }

    public static String launchctlLabel() {
        return System.getProperty("aqli.litert.fast_run.daemon_launchctl_label",
                "tech.kayys.aqli.litert-fast-daemon");
    }

    public static void removeLaunchctlDaemon() {
        if (!isMacOs()) {
            return;
        }
        try {
            new ProcessBuilder("/bin/launchctl", "remove", launchctlLabel())
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start()
                    .waitFor(2, TimeUnit.SECONDS);
        } catch (Exception ignored) {
        }
    }

    public static String shellQuote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    public static void copyAqliSystemProperties(List<String> command) {
        Properties properties = System.getProperties();
        for (String name : properties.stringPropertyNames()) {
            if (!name.startsWith("aqli.litert.")) {
                continue;
            }
            String value = properties.getProperty(name);
            if (value != null) {
                command.add("-D" + name + "=" + value);
            }
        }
    }

    public static int runDaemon() {
        try {
            Files.createDirectories(daemonRunDir());
            Files.createDirectories(LiteRtEngineExecutionSupport.cacheDir());
        } catch (IOException e) {
            System.err.println("Failed to create LiteRT-LM daemon directories: " + LiteRtEngineExecutionSupport.summarize(e));
            return 1;
        }
        AtomicBoolean stop = new AtomicBoolean(false);
        int port = -1;
        try (ServerSocket server = new ServerSocket(0, 16, InetAddress.getLoopbackAddress());
             LiteRTEngineCache<Engine> engineCache = new LiteRTEngineCache<>()) {
            LiteRtRouteResolver.RouteResolutionCache routeCache = new LiteRtRouteResolver.RouteResolutionCache();
            port = server.getLocalPort();
            writeDaemonPort(port);
            final int daemonPort = port;
            Runtime.getRuntime().addShutdownHook(new Thread(
                    () -> daemonLog("shutdown hook port=%d", daemonPort),
                    "aqli-litert-fast-daemon-shutdown-log"));
            server.setSoTimeout(1000);
            long lastRequestNanos = System.nanoTime();
            long idleSeconds = Long.getLong("aqli.litert.fast_run.daemon_idle_seconds", 900L);
            long idleNanos = TimeUnit.SECONDS.toNanos(idleSeconds);
            daemonLog("started port=%d pid=%d idleSeconds=%d keyHash=%s",
                    port,
                    ProcessHandle.current().pid(),
                    idleSeconds,
                    daemonKeyHash());
            while (!stop.get()) {
                try (Socket socket = server.accept()) {
                    lastRequestNanos = System.nanoTime();
                    boolean shouldStop = handleDaemonClient(socket, engineCache, routeCache);
                    stop.set(shouldStop);
                    daemonLog("request complete port=%d stop=%s", port, shouldStop);
                } catch (SocketTimeoutException ignored) {
                    if (System.nanoTime() - lastRequestNanos > idleNanos) {
                        daemonLog("idle timeout after %ds", idleSeconds);
                        break;
                    }
                }
            }
            return 0;
        } catch (Throwable throwable) {
            System.err.println("LiteRT-LM daemon failed: " + LiteRtEngineExecutionSupport.summarize(throwable));
            if (Boolean.getBoolean("aqli.litert.fast_run.debug")) {
                throwable.printStackTrace(System.err);
            }
            return 1;
        } finally {
            daemonLog("stopped port=%d", port);
            deleteDaemonPortFileIfPort(port);
        }
    }

    public static boolean handleDaemonClient(
            Socket socket,
            LiteRTEngineCache<Engine> engineCache,
            LiteRtRouteResolver.RouteResolutionCache routeCache) {
        try {
            DataInputStream in = new DataInputStream(socket.getInputStream());
            DataOutputStream framed = new DataOutputStream(socket.getOutputStream());
            String magic = LiteRTDaemonProtocol.readString(in);
            if (LiteRTDaemonProtocol.STOP_MAGIC.equals(magic)) {
                daemonLog("stop requested");
                LiteRTDaemonProtocol.writeStatus(framed, 0);
                return true;
            }
            boolean prewarmRequest = LiteRTDaemonProtocol.PREWARM_MAGIC.equals(magic);
            if (!LiteRTDaemonProtocol.RUN_MAGIC.equals(magic) && !prewarmRequest) {
                LiteRTDaemonProtocol.writeStatus(framed, StandaloneRunProtocol.FALLBACK_TO_FULL_CLI);
                return false;
            }
            int argCount = in.readInt();
            if (argCount < 0 || argCount > 256) {
                LiteRTDaemonProtocol.writeStatus(framed, StandaloneRunProtocol.FALLBACK_TO_FULL_CLI);
                return false;
            }
            String[] rawArgs = new String[argCount];
            for (int i = 0; i < argCount; i++) {
                rawArgs[i] = LiteRTDaemonProtocol.readString(in);
            }
            LiteRTRunArguments parsed = LiteRTRunArguments.parse(rawArgs);
            if (!parsed.isSupportedRequest()) {
                LiteRTDaemonProtocol.writeStatus(framed, StandaloneRunProtocol.FALLBACK_TO_FULL_CLI);
                return false;
            }
            Optional<LiteRtRouteResolver.RouteResolution> route = routeCache.resolve(parsed);
            if (route.isEmpty()) {
                LiteRTDaemonProtocol.writeStatus(framed, StandaloneRunProtocol.FALLBACK_TO_FULL_CLI);
                return false;
            }
            daemonLog("%s request model=%s backend=%s maxTokens=%d",
                    prewarmRequest ? "prewarm" : "run",
                    route.get().path().getFileName(),
                    LiteRtEngineExecutionSupport.normalizedBackend(parsed.backend()),
                    parsed.maxTokens());
            try (PrintStream out = new PrintStream(new LiteRTDaemonProtocol.FramedOutputStream(framed, 1), true, StandardCharsets.UTF_8);
                 PrintStream err = new PrintStream(new LiteRTDaemonProtocol.FramedOutputStream(framed, 2), true, StandardCharsets.UTF_8)) {
                if (prewarmRequest) {
                    LiteRtEngineExecutionSupport.prewarmEngine(route.get().path(), parsed, out, engineCache);
                } else {
                    LiteRtEngineExecutionSupport.generate(route.get(), parsed, out, err, engineCache, "daemon");
                }
                out.flush();
                err.flush();
            }
            LiteRTDaemonProtocol.writeStatus(framed, 0);
        } catch (Throwable throwable) {
            daemonLog("request failed reason=%s", LiteRtEngineExecutionSupport.summarize(throwable));
            try {
                DataOutputStream framed = new DataOutputStream(socket.getOutputStream());
                LiteRTDaemonProtocol.writeFrame(framed, 2, ("LiteRT-LM daemon request failed: " + LiteRtEngineExecutionSupport.summarize(throwable) + System.lineSeparator())
                        .getBytes(StandardCharsets.UTF_8));
                LiteRTDaemonProtocol.writeStatus(framed, StandaloneRunProtocol.FALLBACK_TO_FULL_CLI);
            } catch (IOException ignored) {
            }
        }
        return false;
    }


    public static int stopDaemon() {
        OptionalInt port = readDaemonPort();
        if (port.isEmpty()) {
            return 0;
        }
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port.getAsInt()),
                    daemonConnectTimeoutMillis());
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            DataInputStream in = new DataInputStream(socket.getInputStream());
            LiteRTDaemonProtocol.writeString(out, LiteRTDaemonProtocol.STOP_MAGIC);
            out.flush();
            while (true) {
                int channel = in.read();
                if (channel < 0) {
                    break;
                }
                int length = in.readInt();
                if (channel == 0) {
                    break;
                }
                in.skipNBytes(length);
            }
        } catch (Exception ignored) {
        } finally {
            deleteDaemonPortFile();
            removeLaunchctlDaemon();
        }
        return 0;
    }

    public static Path daemonRunDir() {
        return Path.of(System.getProperty("user.home"), ".aqli", "run");
    }

    public static Path daemonPortFile() {
        return daemonRunDir().resolve("litert-fast-daemon.port");
    }

    public static Path daemonLogFile() {
        return Path.of(System.getProperty("user.home"), ".aqli", "logs", "litert-fast-daemon.log");
    }

    public static OptionalInt readDaemonPort() {
        Optional<DaemonInfo> info = readDaemonInfo();
        if (info.isEmpty()) {
            return OptionalInt.empty();
        }
        if (strictDaemonKey() && !daemonKey().equals(info.get().key())) {
            discardStaleDaemon(info.get());
            return OptionalInt.empty();
        }
        if (verifyDaemonPid() && info.get().pid() > 0 && !isDaemonProcessAlive(info.get().pid())) {
            discardStaleDaemon(info.get());
            return OptionalInt.empty();
        }
        return OptionalInt.of(info.get().port());
    }

    public static Optional<DaemonInfo> readDaemonInfo() {
        try {
            Path portFile = daemonPortFile();
            if (!Files.isRegularFile(portFile)) {
                return Optional.empty();
            }
            List<String> lines = Files.readAllLines(portFile, StandardCharsets.UTF_8);
            if (lines.isEmpty()) {
                return Optional.empty();
            }
            int port = Integer.parseInt(lines.get(0).trim());
            long pid = lines.size() > 1 ? Long.parseLong(lines.get(1).trim()) : -1L;
            String key = lines.size() > 2 ? lines.get(2).trim() : "";
            return port > 0 && port <= 65535
                    ? Optional.of(new DaemonInfo(port, pid, key))
                    : Optional.empty();
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    public static void writeDaemonPort(int port) throws IOException {
        Files.writeString(daemonPortFile(),
                port + System.lineSeparator()
                        + ProcessHandle.current().pid() + System.lineSeparator()
                        + daemonKey() + System.lineSeparator(),
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE);
    }

    public static String daemonKey() {
        String classPath = System.getProperty("java.class.path", "");
        if (!classPath.isBlank() && classPath.indexOf(File.pathSeparatorChar) < 0) {
            try {
                Path jar = Path.of(classPath);
                if (Files.isRegularFile(jar)) {
                    Path normalized = jar.toAbsolutePath().normalize();
                    return normalized
                            + "|size=" + Files.size(normalized)
                            + "|mtime=" + Files.getLastModifiedTime(normalized).toMillis();
                }
            } catch (Exception ignored) {
                // Fall through to the raw classpath identity below.
            }
        }
        return classPath;
    }

    public static String daemonKeyHash() {
        return Integer.toHexString(daemonKey().hashCode());
    }

    public static boolean isDaemonProcessAlive(long pid) {
        if (pid <= 0 || pid == ProcessHandle.current().pid()) {
            return false;
        }
        try {
            Optional<ProcessHandle> handle = ProcessHandle.of(pid);
            return handle.isPresent() && handle.get().isAlive();
        } catch (Exception ignored) {
            return false;
        }
    }

    public static void daemonLog(String format, Object... args) {
        System.err.printf("%tF %<tT [litert-daemon] %s%n",
                System.currentTimeMillis(),
                String.format(Locale.ROOT, format, args));
        System.err.flush();
    }

    public static void discardStaleDaemon(DaemonInfo info) {
        deleteDaemonPortFile();
        try {
            terminateStaleDaemonProcess(info.pid());
        } catch (Exception ignored) {
        } finally {
            removeLaunchctlDaemon();
        }
    }

    public static void terminateStaleDaemonProcess(long pid) {
        if (!isDaemonProcessAlive(pid)) {
            return;
        }
        try {
            ProcessHandle process = ProcessHandle.of(pid).orElse(null);
            if (process == null || !process.isAlive()) {
                return;
            }
            if (staleDaemonForceKill()) {
                process.destroyForcibly();
            } else {
                process.destroy();
            }
            process.onExit().get(staleDaemonKillWaitMillis(), TimeUnit.MILLISECONDS);
        } catch (Exception ignored) {
            ProcessHandle.of(pid).ifPresent(ProcessHandle::destroyForcibly);
        }
    }

    public static boolean staleDaemonForceKill() {
        return Boolean.parseBoolean(System.getProperty("aqli.litert.fast_run.stale_daemon_force_kill", "true"));
    }

    public static long staleDaemonKillWaitMillis() {
        return Math.max(100L, Long.getLong("aqli.litert.fast_run.stale_daemon_kill_wait_ms", 2000L));
    }

    public static boolean strictDaemonKey() {
        return Boolean.parseBoolean(System.getProperty("aqli.litert.fast_run.strict_daemon_key", "true"));
    }

    public static boolean verifyDaemonPid() {
        return Boolean.parseBoolean(System.getProperty("aqli.litert.fast_run.verify_daemon_pid", "true"));
    }

    public static void deleteDaemonPortFile() {
        try {
            Files.deleteIfExists(daemonPortFile());
        } catch (IOException ignored) {
        }
    }

    public static void deleteDaemonPortFileIfPort(int port) {
        if (port <= 0) {
            return;
        }
        OptionalInt current = readDaemonPort();
        if (current.isPresent() && current.getAsInt() == port) {
            deleteDaemonPortFile();
        }
    }

    public static int daemonConnectTimeoutMillis() {
        return Integer.getInteger("aqli.litert.fast_run.daemon_connect_timeout_ms", 1000);
    }

    public static int daemonStartTimeoutMillis() {
        return Integer.getInteger("aqli.litert.fast_run.daemon_start_timeout_ms", 20_000);
    }

    public static long daemonRequestRetryMillis() {
        return Math.max(0L, Long.getLong("aqli.litert.fast_run.daemon_request_retry_ms", 2_000L));
    }

    public static long daemonRequestRetrySleepMillis() {
        return Math.max(10L, Long.getLong("aqli.litert.fast_run.daemon_request_retry_sleep_ms", 75L));
    }

    public static record DaemonInfo(int port, long pid, String key) {
    }

}
