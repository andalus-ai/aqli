package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

class GgufStandaloneRunExecutorTest {

    @Test
    void fallbackLeavesFullCliInControl() {
        AtomicInteger successCalls = new AtomicInteger();
        AtomicInteger failureCalls = new AtomicInteger();
        AtomicInteger hardExitCalls = new AtomicInteger();

        boolean handled = GgufStandaloneRunExecutor.execute(
                new String[] {"run"},
                args -> StandaloneRunProtocol.FALLBACK_TO_FULL_CLI,
                successCalls::incrementAndGet,
                failureCalls::set,
                () -> true,
                hardExitCalls::set);

        assertFalse(handled);
        assertEquals(0, successCalls.get());
        assertEquals(0, failureCalls.get());
        assertEquals(0, hardExitCalls.get());
    }

    @Test
    void successfulRunHonorsHardExitPolicyAndContinuesSuccessCallback() {
        AtomicInteger successCalls = new AtomicInteger();
        AtomicInteger hardExitStatus = new AtomicInteger(-1);

        boolean handled = GgufStandaloneRunExecutor.execute(
                new String[] {"run"},
                args -> 0,
                successCalls::incrementAndGet,
                status -> {},
                () -> true,
                hardExitStatus::set);

        assertTrue(handled);
        assertEquals(0, hardExitStatus.get());
        assertEquals(1, successCalls.get());
    }

    @Test
    void successfulRunSkipsHardExitWhenDisabled() {
        AtomicInteger successCalls = new AtomicInteger();
        AtomicInteger hardExitCalls = new AtomicInteger();

        boolean handled = GgufStandaloneRunExecutor.execute(
                new String[] {"run"},
                args -> 0,
                successCalls::incrementAndGet,
                status -> {},
                () -> false,
                hardExitCalls::set);

        assertTrue(handled);
        assertEquals(1, successCalls.get());
        assertEquals(0, hardExitCalls.get());
    }

    @Test
    void executionFailureForwardsExitStatus() {
        AtomicInteger successCalls = new AtomicInteger();
        AtomicReference<Integer> failureStatus = new AtomicReference<>();

        boolean handled = GgufStandaloneRunExecutor.execute(
                new String[] {"run"},
                args -> 9,
                successCalls::incrementAndGet,
                failureStatus::set,
                () -> true,
                status -> {});

        assertTrue(handled);
        assertEquals(0, successCalls.get());
        assertEquals(9, failureStatus.get());
    }

    @Test
    void forwardsOriginalArgumentArrayToRunner() {
        String[] expected = {"run", "--model", "model"};
        AtomicReference<String[]> actual = new AtomicReference<>();

        GgufStandaloneRunExecutor.execute(
                expected,
                args -> {
                    actual.set(args);
                    return StandaloneRunProtocol.FALLBACK_TO_FULL_CLI;
                },
                () -> {},
                status -> {},
                () -> false,
                status -> {});

        assertTrue(actual.get() == expected);
    }
}
