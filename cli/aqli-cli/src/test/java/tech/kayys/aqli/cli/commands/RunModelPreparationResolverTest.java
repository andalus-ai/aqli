package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
<<<<<<< HEAD
=======
import static org.junit.jupiter.api.Assertions.assertThrows;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
<<<<<<< HEAD
=======
import java.util.concurrent.atomic.AtomicInteger;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import tech.kayys.aqli.sdk.model.ModelResolution;
import tech.kayys.aqli.sdk.runtime.AqliRuntime;

class RunModelPreparationResolverTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void forcedHuggingFaceRefreshUsesRepositoryFallbackInsteadOfCachedRuntimeResolution() throws Exception {
        Path model = Files.createFile(temporaryDirectory.resolve("model.safetensors"));
        LocalModelIndex.Entry entry = new LocalModelIndex.Entry();
        entry.path = model.toString();
        entry.format = "safetensor";

        java.util.concurrent.atomic.AtomicBoolean runtimePreparationCalled =
                new java.util.concurrent.atomic.AtomicBoolean();
        AqliRuntime runtime = (AqliRuntime) Proxy.newProxyInstance(
                AqliRuntime.class.getClassLoader(),
                new Class<?>[] { AqliRuntime.class },
                (proxy, method, args) -> {
                    if ("prepareModel".equals(method.getName())) {
                        runtimePreparationCalled.set(true);
                        throw new AssertionError("forced refresh must bypass cached runtime preparation");
                    }
                    throw new UnsupportedOperationException(method.getName());
                });

        RunModelPreparationResolver.Result result = RunModelPreparationResolver.resolve(
                new RunModelPreparationResolver.Options(
                        "hf:org/model", "hf:org/model", null, null,
                        null, null, null, false, true, false, true, List.of()),
                runtime,
                reference -> entry,
                ignored -> "safetensor",
                ignored -> "safetensor",
                path -> null,
                (reference, provider) -> false,
                progress -> { });

        assertTrue(result.successful());
        assertTrue(result.customModelPathUsed());
        assertEquals(model.toString(), result.localPath());
        assertTrue(!runtimePreparationCalled.get());
    }

    @Test
    void acceptsSdkResolvedLocalModelAndPreservesRequestedProvider() throws Exception {
        Path model = Files.createDirectory(temporaryDirectory.resolve("model"));
        AqliRuntime runtime = (AqliRuntime) Proxy.newProxyInstance(
                AqliRuntime.class.getClassLoader(),
                new Class<?>[] { AqliRuntime.class },
                (proxy, method, args) -> {
                    if ("prepareModel".equals(method.getName())) {
                        return new ModelResolution("resolved-model", model.toString(), null, "runtime-provider", null);
                    }
                    throw new UnsupportedOperationException(method.getName());
                });

        RunModelPreparationResolver.Result result = RunModelPreparationResolver.resolve(
                new RunModelPreparationResolver.Options(
                        "requested-model", "hf:org/model", null, "explicit-provider",
                        null, null, null, false, false, true, true, List.of()),
                runtime,
                reference -> null,
                entry -> null,
                entry -> null,
                path -> null,
                (reference, provider) -> false,
                progress -> { });

        assertTrue(result.successful());
        assertTrue(result.customModelPathUsed());
        assertEquals("resolved-model", result.modelId());
        assertEquals(model.toString(), result.localPath());
        assertEquals("explicit-provider", result.providerId());
        assertEquals(1, result.notices().size());
        assertTrue(result.notices().get(0).startsWith("Model ready at:"));
    }
<<<<<<< HEAD
=======

    @Test
    void sdkPreparationFailureCanRecoverThroughRepositoryFallbackOnce() throws Exception {
        Path model = Files.createFile(temporaryDirectory.resolve("recovered.safetensors"));
        LocalModelIndex.Entry entry = new LocalModelIndex.Entry();
        entry.path = model.toString();
        entry.format = "safetensor";
        AtomicInteger fallbackCalls = new AtomicInteger();
        AqliRuntime runtime = runtimeThrowing(new IllegalStateException("runtime unavailable"));

        RunModelPreparationResolver.Result result = RunModelPreparationResolver.resolve(
                options(), runtime,
                reference -> {
                    fallbackCalls.incrementAndGet();
                    return entry;
                },
                ignored -> "cpu",
                ignored -> "safetensor",
                ignored -> null,
                (reference, provider) -> false,
                progress -> { });

        assertTrue(result.successful());
        assertTrue(result.customModelPathUsed());
        assertEquals(model.toAbsolutePath().toString(), result.localPath());
        assertEquals(1, fallbackCalls.get());
    }

    @Test
    void repositoryFallbackFailureIsNotRetried() {
        AtomicInteger fallbackCalls = new AtomicInteger();
        AqliRuntime runtime = runtimeReturning(new ModelResolution("requested-model", null, null));

        RunModelPreparationResolver.Result result = RunModelPreparationResolver.resolve(
                options(), runtime,
                reference -> {
                    fallbackCalls.incrementAndGet();
                    throw new IllegalStateException("repository unavailable");
                },
                ignored -> null,
                ignored -> null,
                ignored -> null,
                (reference, provider) -> false,
                progress -> { });

        assertTrue(!result.successful());
        assertTrue(result.stopExecution());
        assertTrue(result.error().contains("repository unavailable"));
        assertEquals(1, fallbackCalls.get());
    }

    @Test
    void providerInferenceFailureDoesNotRepeatRepositoryLookup() throws Exception {
        Path model = Files.createFile(temporaryDirectory.resolve("inference-failure.safetensors"));
        LocalModelIndex.Entry entry = new LocalModelIndex.Entry();
        entry.path = model.toString();
        entry.format = "safetensor";
        AtomicInteger fallbackCalls = new AtomicInteger();
        AqliRuntime runtime = runtimeReturning(new ModelResolution("requested-model", null, null));

        RunModelPreparationResolver.Result result = RunModelPreparationResolver.resolve(
                options(), runtime,
                reference -> {
                    fallbackCalls.incrementAndGet();
                    return entry;
                },
                ignored -> {
                    throw new IllegalStateException("provider inference failed");
                },
                ignored -> "safetensor",
                ignored -> null,
                (reference, provider) -> false,
                progress -> { });

        assertTrue(!result.successful());
        assertTrue(result.error().contains("provider inference failed"));
        assertEquals(1, fallbackCalls.get());
    }

    @Test
    void compatibilityCheckFailureDoesNotTriggerRepositoryFallback() throws Exception {
        Path model = Files.createDirectory(temporaryDirectory.resolve("prepared-model"));
        AtomicInteger fallbackCalls = new AtomicInteger();
        AqliRuntime runtime = runtimeReturning(
                new ModelResolution("resolved-model", model.toString(), "check compatibility", "provider", null));

        assertThrows(IllegalStateException.class, () -> RunModelPreparationResolver.resolve(
                options(), runtime,
                reference -> {
                    fallbackCalls.incrementAndGet();
                    return null;
                },
                ignored -> null,
                ignored -> null,
                ignored -> {
                    throw new IllegalStateException("compatibility check failed");
                },
                (reference, provider) -> false,
                progress -> { }));

        assertEquals(0, fallbackCalls.get());
    }

    private RunModelPreparationResolver.Options options() {
        return new RunModelPreparationResolver.Options(
                "requested-model", "hf:org/model", null, null,
                null, null, null, false, false, false, true, List.of());
    }

    private AqliRuntime runtimeThrowing(RuntimeException failure) {
        return (AqliRuntime) Proxy.newProxyInstance(
                AqliRuntime.class.getClassLoader(),
                new Class<?>[] { AqliRuntime.class },
                (proxy, method, args) -> {
                    if ("prepareModel".equals(method.getName())) {
                        throw failure;
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }

    private AqliRuntime runtimeReturning(ModelResolution resolution) {
        return (AqliRuntime) Proxy.newProxyInstance(
                AqliRuntime.class.getClassLoader(),
                new Class<?>[] { AqliRuntime.class },
                (proxy, method, args) -> {
                    if ("prepareModel".equals(method.getName())) {
                        return resolution;
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }

>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
}
