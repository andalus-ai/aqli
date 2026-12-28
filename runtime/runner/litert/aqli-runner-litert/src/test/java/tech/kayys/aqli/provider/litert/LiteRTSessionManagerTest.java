package tech.kayys.aqli.provider.litert;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LiteRTSessionManagerTest {

    @TempDir
    Path tempDir;

    @Test
    void exposesExecutionStatusForActiveAndPooledSessions() throws Exception {
        LiteRTSessionManager manager = new LiteRTSessionManager(config(tempDir));
        Path modelPath = tempDir.resolve("execution-status.litertlm");
        Files.writeString(modelPath, "dummy");
        LiteRTExecutionStatus expected = new LiteRTExecutionStatus(
                "OFFICIAL_LITERTLM_JVM", "GPU", "CPU", true, "GPU initialization failed");
        DummyRunner runner = new DummyRunner(expected);
        LiteRTRunnerConfig runnerConfig = new LiteRTRunnerConfig(1, true, false, "metal", "auto");

        LiteRTSessionManager.SessionContext active = manager.getSession(
                "tenant-private", "model-private", modelPath, runnerConfig,
                (ignoredPath, ignoredConfig) -> runner);
        assertTrue(manager.executionStatuses().contains(expected));
        assertEquals(expected, active.executionStatus());

        manager.releaseSession("tenant-private", "model-private", active);
        assertTrue(manager.executionStatuses().contains(expected),
                "idle pooled sessions remain visible to runtime diagnostics");
        manager.shutdown();
        assertTrue(manager.executionStatuses().isEmpty());
    }

    @Test
    void separatesPoolsForDifferentModelPathsAndExecutionConfigurations() throws Exception {
        LiteRTSessionManager manager = new LiteRTSessionManager(config(tempDir));
        Path firstPath = tempDir.resolve("first.litertlm");
        Path secondPath = tempDir.resolve("second.litertlm");
        Files.writeString(firstPath, "first");
        Files.writeString(secondPath, "second");

        DummyRunner firstRunner = new DummyRunner();
        DummyRunner secondRunner = new DummyRunner();
        LiteRTSessionManager.SessionContext first = manager.getSession(
                "tenant-a", "same-model-id", firstPath,
                new LiteRTRunnerConfig(1, false, false, "auto", "auto"),
                (ignoredPath, ignoredConfig) -> firstRunner);
        LiteRTSessionManager.SessionContext second = manager.getSession(
                "tenant-a", "same-model-id", secondPath,
                new LiteRTRunnerConfig(2, true, false, "metal", "auto"),
                (ignoredPath, ignoredConfig) -> secondRunner);

        assertNotSame(first.runner(), second.runner());
        manager.releaseSession("tenant-a", "same-model-id", first);
        manager.releaseSession("tenant-a", "same-model-id", second);
        manager.shutdown();
    }

    @Test
    void duplicateReleaseDoesNotMakeOneNativeRunnerAvailableTwice() throws Exception {
        LiteRTSessionManager manager = new LiteRTSessionManager(config(tempDir));
        Path modelPath = tempDir.resolve("duplicate-release.litertlm");
        Files.writeString(modelPath, "dummy");
        LiteRTRunnerConfig runnerConfig = new LiteRTRunnerConfig(1, false, false, "auto", "auto");
        DummyRunner firstRunner = new DummyRunner();

        LiteRTSessionManager.SessionContext first = manager.getSession(
                "tenant-a", "demo", modelPath, runnerConfig, (ignoredPath, ignoredConfig) -> firstRunner);
        manager.releaseSession("tenant-a", "demo", first);
        manager.releaseSession("tenant-a", "demo", first);

        LiteRTSessionManager.SessionContext reused = manager.getSession(
                "tenant-a", "demo", modelPath, runnerConfig, (ignoredPath, ignoredConfig) -> new DummyRunner());
        LiteRTSessionManager.SessionContext distinct = manager.getSession(
                "tenant-a", "demo", modelPath, runnerConfig, (ignoredPath, ignoredConfig) -> new DummyRunner());

        assertNotSame(reused, distinct);
        assertNotSame(reused.runner(), distinct.runner());

        manager.releaseSession("tenant-a", "demo", reused);
        manager.releaseSession("tenant-a", "demo", distinct);
        manager.shutdown();
    }

    @Test
    void shutdownDefersClosingActiveNativeRunnerUntilLeaseRelease() throws Exception {
        LiteRTSessionManager manager = new LiteRTSessionManager(config(tempDir));
        Path modelPath = tempDir.resolve("active-shutdown.litertlm");
        Files.writeString(modelPath, "dummy");
        DummyRunner runner = new DummyRunner();
        LiteRTRunnerConfig runnerConfig = new LiteRTRunnerConfig(1, false, false, "auto", "auto");

        LiteRTSessionManager.SessionContext active = manager.getSession(
                "tenant-a", "demo", modelPath, runnerConfig, (ignoredPath, ignoredConfig) -> runner);

        manager.shutdown();
        assertTrue(runner.closed == 0, "active inference runner must not be closed by concurrent shutdown");
        manager.releaseSession("tenant-a", "demo", active);
        assertTrue(runner.closed == 1, "active runner must close after its lease is released");
        assertThrows(IllegalStateException.class,
                () -> manager.getSession("tenant-a", "demo", modelPath, runnerConfig,
                        (ignoredPath, ignoredConfig) -> new DummyRunner()));
    }

    @Test
    void acquiresAndReleasesSessionUsingPool() throws Exception {
        LiteRTSessionManager manager = new LiteRTSessionManager(config(tempDir));
 
         Path modelPath = tempDir.resolve("demo.litertlm");
         Files.writeString(modelPath, "dummy");
         LiteRTRunnerConfig runnerConfig = new LiteRTRunnerConfig(1, false, false, "auto", "auto");
         DummyRunner runner = new DummyRunner();
 
         LiteRTSessionManager.SessionContext ctx = manager.getSession(
                 "tenant-a",
                 "demo",
                 modelPath,
                 runnerConfig,
                 (ignoredPath, ignoredConfig) -> runner);
         manager.releaseSession("tenant-a", "demo", ctx);
 
         LiteRTSessionManager.SessionContext reused = manager.getSession(
                 "tenant-a",
                 "demo",
                 modelPath,
                 runnerConfig,
                 (ignoredPath, ignoredConfig) -> runner);
         assertNotNull(reused);
 
         manager.releaseSession("tenant-a", "demo", reused);
         manager.shutdown();
         assertTrue(runner.closed > 0);
     }
 
     static final class DummyRunner extends LiteRTCpuRunner {
         int closed;
         private final LiteRTExecutionStatus status;

         DummyRunner() {
             this(LiteRTExecutionStatus.unavailable("CPU", "test runner"));
         }

         DummyRunner(LiteRTExecutionStatus status) {
             this.status = status;
         }

         @Override
         public LiteRTExecutionStatus executionStatus() {
             return status;
         }

         @Override
         public boolean health() {
             return true;
         }
 
         @Override
         public void close() {
             closed++;
         }
     }
 
     private LiteRTProviderConfig config(Path basePath) {
         return new LiteRTProviderConfig() {
             @Override
             public boolean enabled() {
                 return true;
             }
 
             @Override
             public String modelBasePath() {
                 return basePath.toString();
             }
 
             @Override
             public int threads() {
                 return 1;
             }
 
             @Override
             public boolean gpuEnabled() {
                 return false;
             }
 
             @Override
             public boolean autoMetalEnabled() {
                 return false;
             }
 
             @Override
             public boolean npuEnabled() {
                 return false;
             }
 
             @Override
             public String gpuBackend() {
                 return "auto";
             }
 
             @Override
             public String npuType() {
                 return "auto";
             }
 
             @Override
             public Duration defaultTimeout() {
                 return Duration.ofSeconds(1);
             }
 
             @Override
             public SessionConfig session() {
                 return new SessionConfig() {
                     @Override
                     public int maxPerTenant() {
                         return 2;
                     }
 
                     @Override
                     public int idleTimeoutSeconds() {
                         return 300;
                     }
 
                     @Override
                     public int maxTotal() {
                         return 8;
                     }
                 };
             }
         };
     }
 }
