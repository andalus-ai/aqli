package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class RunLateStandaloneCliHandlerTest {

    @Test
    void liteRtLeavesFullCliInControlForFallbackStatus() {
        AtomicInteger success = new AtomicInteger();
        AtomicInteger failure = new AtomicInteger();

        boolean handled = RunLateStandaloneCliHandler.tryLiteRt(
                true,
                new String[] {"run", "--model", "model.litertlm"},
                args -> StandaloneRunProtocol.FALLBACK_TO_FULL_CLI,
                success::incrementAndGet,
                status -> failure.incrementAndGet());

        assertFalse(handled);
        assertTrue(success.get() == 0);
        assertTrue(failure.get() == 0);
    }

    @Test
    void liteRtSkipsRunnerWhenNotEligible() {
        AtomicInteger calls = new AtomicInteger();

        boolean handled = RunLateStandaloneCliHandler.tryLiteRt(
                false,
                new String[] {"run"},
                args -> {
                    calls.incrementAndGet();
                    return 0;
                },
                () -> {},
                status -> {});

        assertFalse(handled);
        assertTrue(calls.get() == 0);
    }
}
