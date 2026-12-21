package tech.kayys.aqli.provider.litert;

import org.jboss.logging.Logger;

import java.nio.file.Path;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Owns reusable LiteRT runner sessions.
 *
 * <p>Pool identity includes the normalized model path and execution configuration:
 * a model ID alone is not sufficient to safely identify a native runner.</p>
 */
@jakarta.enterprise.context.ApplicationScoped
public class LiteRTSessionManager {

    private static final Logger LOG = Logger.getLogger(LiteRTSessionManager.class);

    private final Map<String, SessionPool> pools = new ConcurrentHashMap<>();
    private final Object lifecycleLock = new Object();
    private final Object capacityLock = new Object();

    private volatile boolean closed;
    private volatile ScheduledExecutorService evictor;

    @jakarta.inject.Inject
    LiteRTProviderConfig config;

    public LiteRTSessionManager() {
    }

    public LiteRTSessionManager(LiteRTProviderConfig config) {
        this.config = config;
    }

    public SessionContext getSession(
            String tenantId, String modelId, Path modelPath, LiteRTRunnerConfig runnerConfig) {
        return getSession(tenantId, modelId, modelPath, runnerConfig, this::createRunner);
    }

    SessionContext getSession(
            String tenantId,
            String modelId,
            Path modelPath,
            LiteRTRunnerConfig runnerConfig,
            RunnerFactory runnerFactory) {
        synchronized (lifecycleLock) {
            ensureOpen();
            Path normalizedPath = modelPath == null ? null : modelPath.toAbsolutePath().normalize();
            String key = poolKey(tenantId, modelId, normalizedPath, runnerConfig);
            SessionPool pool = pools.computeIfAbsent(
                    key, ignored -> new SessionPool(key, tenantId, normalizedPath, runnerConfig));
            return pool.acquire(runnerFactory);
        }
    }

    /** Snapshot of execution paths for currently pooled sessions; no tenant or model identifiers are exposed. */
    public List<LiteRTExecutionStatus> executionStatuses() {
        return pools.values().stream()
                .flatMap(pool -> pool.executionStatuses().stream())
                .distinct()
                .toList();
    }

    public void releaseSession(String tenantId, String modelId, SessionContext sessionContext) {
        if (sessionContext == null) {
            return;
        }
        SessionPool pool = pools.get(sessionContext.poolKey());
        if (pool == null) {
            closeContext(sessionContext);
            return;
        }
        pool.release(sessionContext);
    }

    public void startEvictor() {
        synchronized (lifecycleLock) {
            ensureOpen();
            if (evictor != null) {
                return;
            }
            int idleTimeout = Math.max(1, config.session().idleTimeoutSeconds());
            long intervalSeconds = Math.max(10, idleTimeout / 2L);
            ScheduledExecutorService created = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread thread = new Thread(r, "aqli-litert-session-evictor");
                thread.setDaemon(true);
                return thread;
            });
            created.scheduleAtFixedRate(
                    this::evictIdleSessions, intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
            evictor = created;
            LOG.info("LiteRT session evictor started");
        }
    }

    /**
     * Stops new acquisitions immediately. Idle runners are closed now; active
     * leases are closed when their owners release them, avoiding native-resource
     * destruction while inference is still executing.
     */
    public void shutdown() {
        synchronized (lifecycleLock) {
            if (closed) {
                return;
            }
            closed = true;
            ScheduledExecutorService currentEvictor = evictor;
            evictor = null;
            if (currentEvictor != null) {
                currentEvictor.shutdownNow();
            }
            synchronized (capacityLock) {
                pools.values().forEach(SessionPool::shutdown);
                pools.clear();
            }
        }
        LOG.info("LiteRT session manager shutdown complete");
    }

    int adaptiveIdleTimeoutSeconds() {
        return Math.max(1, config.session().idleTimeoutSeconds());
    }

    private void evictIdleSessions() {
        synchronized (lifecycleLock) {
            if (closed) {
                return;
            }
            long threshold = System.currentTimeMillis() - (adaptiveIdleTimeoutSeconds() * 1000L);
            synchronized (capacityLock) {
                for (var entry : pools.entrySet()) {
                    SessionPool pool = entry.getValue();
                    pool.evictIdle(threshold);
                    if (pool.isDrained()) {
                        pools.remove(entry.getKey(), pool);
                    }
                }
            }
        }
    }

    private void evictIdleSessionsUnderPressure() {
        long threshold = System.currentTimeMillis()
                - (Math.max(5, config.session().idleTimeoutSeconds() / 4) * 1000L);
        for (SessionPool pool : pools.values()) {
            pool.evictIdle(threshold);
        }
    }

    private int totalSessionCount() {
        return pools.values().stream().mapToInt(SessionPool::totalCount).sum();
    }

    private String poolKey(
            String tenantId, String modelId, Path modelPath, LiteRTRunnerConfig runnerConfig) {
        String normalizedTenant = tenantId == null || tenantId.isBlank() ? "community" : tenantId;
        String normalizedModel = modelId == null || modelId.isBlank() ? "<unknown>" : modelId;
        return normalizedTenant + "|" + normalizedModel + "|"
                + (modelPath == null ? "" : modelPath) + "|"
                + (runnerConfig == null ? LiteRTRunnerConfig.defaults() : runnerConfig);
    }

    private LiteRTCpuRunner createRunner(Path modelPath, LiteRTRunnerConfig runnerConfig) {
        LiteRTCpuRunner runner = new LiteRTCpuRunner();
        runner.initialize(modelPath, runnerConfig);
        return runner;
    }

    private void closeContext(SessionContext context) {
        if (context == null || !context.markClosed()) {
            return;
        }
        closeRunner(context.runner());
    }

    private void closeRunner(LiteRTCpuRunner runner) {
        if (runner == null) {
            return;
        }
        try {
            runner.close();
        } catch (Exception e) {
            LOG.warnf(e, "Failed to close LiteRT runner");
        }
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("LiteRT session manager has been shut down");
        }
    }

    public void registerAdaptiveMetrics(Object meterRegistry) {
        // Metrics are exposed through the provider's observability SPI.
    }

    interface RunnerFactory {
        LiteRTCpuRunner create(Path modelPath, LiteRTRunnerConfig runnerConfig);
    }

    public static final class SessionContext {
        private final LiteRTCpuRunner runner;
        private final String poolKey;
        private final AtomicBoolean closed = new AtomicBoolean();
        private volatile long releasedAt;

        SessionContext(LiteRTCpuRunner runner, String poolKey) {
            this.runner = runner;
            this.poolKey = poolKey;
        }

        public LiteRTCpuRunner runner() {
            return runner;
        }

        public LiteRTExecutionStatus executionStatus() {
            return runner.executionStatus();
        }

        public long releasedAt() {
            return releasedAt;
        }

        String poolKey() {
            return poolKey;
        }

        boolean markClosed() {
            return closed.compareAndSet(false, true);
        }

        void markReleased() {
            releasedAt = System.currentTimeMillis();
        }
    }

    private final class SessionPool {
        private final String poolKey;
        private final String tenantId;
        private final Path modelPath;
        private final LiteRTRunnerConfig runnerConfig;
        private final ConcurrentHashMap<SessionContext, Boolean> active = new ConcurrentHashMap<>();
        private final ConcurrentLinkedDeque<SessionContext> idle = new ConcurrentLinkedDeque<>();
        private final Semaphore permits;
        private volatile boolean shuttingDown;

        private SessionPool(
                String poolKey, String tenantId, Path modelPath, LiteRTRunnerConfig runnerConfig) {
            this.poolKey = poolKey;
            this.tenantId = tenantId;
            this.modelPath = modelPath;
            this.runnerConfig = runnerConfig == null ? LiteRTRunnerConfig.defaults() : runnerConfig;
            this.permits = new Semaphore(Math.max(1, config.session().maxPerTenant()), true);
        }

        SessionContext acquire(RunnerFactory factory) {
            long timeoutSeconds = Math.max(1L, config.defaultTimeout().toSeconds());
            try {
                if (!permits.tryAcquire(timeoutSeconds, TimeUnit.SECONDS)) {
                    throw new IllegalStateException(
                            "LiteRT session pool exhausted for tenant '" + tenantId + "'");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted acquiring LiteRT session", e);
            }

            boolean handedOff = false;
            try {
                synchronized (capacityLock) {
                    ensureOpen();
                    if (shuttingDown) {
                        throw new IllegalStateException("LiteRT session pool is shutting down");
                    }

                    SessionContext reused = pollIdle();
                    if (reused != null) {
                        active.put(reused, Boolean.TRUE);
                        handedOff = true;
                        return reused;
                    }

                    int maxTotal = Math.max(1, config.session().maxTotal());
                    if (totalSessionCount() >= maxTotal) {
                        evictIdleSessionsUnderPressure();
                    }
                    if (totalSessionCount() >= maxTotal) {
                        throw new IllegalStateException("LiteRT global session pool exhausted");
                    }

                    LiteRTCpuRunner runner = factory.create(modelPath, runnerConfig);
                    if (runner == null) {
                        throw new IllegalStateException("LiteRT runner factory returned null");
                    }
                    SessionContext created = new SessionContext(runner, poolKey);
                    active.put(created, Boolean.TRUE);
                    handedOff = true;
                    return created;
                }
            } finally {
                if (!handedOff) {
                    permits.release();
                }
            }
        }

        void release(SessionContext sessionContext) {
            synchronized (capacityLock) {
                if (!active.remove(sessionContext, Boolean.TRUE)) {
                    return;
                }
                sessionContext.markReleased();
                if (shuttingDown || closed) {
                    closeContext(sessionContext);
                } else {
                    idle.addLast(sessionContext);
                }
                permits.release();
            }
        }

        int evictIdle(long idleThreshold) {
            int evicted = 0;
            for (SessionContext context : idle) {
                if (context.releasedAt() > 0
                        && context.releasedAt() < idleThreshold
                        && idle.remove(context)) {
                    closeContext(context);
                    evicted++;
                }
            }
            return evicted;
        }

        SessionContext pollIdle() {
            SessionContext context;
            while ((context = idle.pollFirst()) != null) {
                if (!context.runner().health()) {
                    closeContext(context);
                    continue;
                }
                return context;
            }
            return null;
        }

        List<LiteRTExecutionStatus> executionStatuses() {
            List<LiteRTExecutionStatus> statuses = new ArrayList<>();
            active.keySet().forEach(context -> statuses.add(context.executionStatus()));
            idle.forEach(context -> statuses.add(context.executionStatus()));
            return List.copyOf(statuses);
        }

        int totalCount() {
            return active.size() + idle.size();
        }

        boolean isDrained() {
            return active.isEmpty() && idle.isEmpty();
        }

        void shutdown() {
            shuttingDown = true;
            SessionContext context;
            while ((context = idle.pollFirst()) != null) {
                closeContext(context);
            }
            // Active sessions are intentionally closed by release(), not here.
        }
    }
}
