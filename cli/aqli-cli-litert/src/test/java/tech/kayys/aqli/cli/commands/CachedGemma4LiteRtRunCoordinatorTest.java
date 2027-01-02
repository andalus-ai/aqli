package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class CachedGemma4LiteRtRunCoordinatorTest {

    @Test
    void ineligibleRequestDoesNotLookUpArtifactOrInvokeRunner() {
        AtomicInteger lookups = new AtomicInteger();
        AtomicInteger runs = new AtomicInteger();

        CachedGemma4LiteRtRunCoordinator.Result result =
                CachedGemma4LiteRtRunCoordinator.execute(
                        false,
                        "google/gemma-4-mobile-qat",
                        false,
                        false,
                        model -> {
                            lookups.incrementAndGet();
                            return Optional.of("/cache/model");
                        },
                        path -> new String[] {"run", path},
                        args -> {
                            runs.incrementAndGet();
                            return 0;
                        },
                        () -> {},
                        status -> {});

        assertFalse(result.selected());
        assertFalse(result.handled());
        assertEquals(0, lookups.get());
        assertEquals(0, runs.get());
    }

    @Test
    void missingCachedArtifactLeavesNormalRuntimeSelectionInControl() {
        AtomicInteger runs = new AtomicInteger();

        CachedGemma4LiteRtRunCoordinator.Result result =
                CachedGemma4LiteRtRunCoordinator.execute(
                        true,
                        "google/gemma-4-mobile-qat",
                        false,
                        false,
                        model -> Optional.empty(),
                        path -> new String[] {"run", path},
                        args -> {
                            runs.incrementAndGet();
                            return 0;
                        },
                        () -> {},
                        status -> {});

        assertFalse(result.selected());
        assertFalse(result.handled());
        assertEquals(0, runs.get());
    }
}
