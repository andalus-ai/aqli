package tech.kayys.aqli.cli.commands;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.ToIntFunction;

/**
 * Executes the standalone GGUF runner and translates its status into the
 * full CLI's continuation or termination contract.
 *
 * <p>Route eligibility and argument construction remain outside this class.
 * The runner owns its own hard-exit policy; this adapter preserves that
 * policy while keeping process actions injectable for tests.</p>
 */
final class GgufStandaloneRunExecutor {

    private GgufStandaloneRunExecutor() {
    }

    static boolean execute(
            String[] args,
            ToIntFunction<String[]> runner,
            Runnable onSuccess,
            IntConsumer onFailure,
            BooleanSupplier hardExitAfterRun,
            IntConsumer hardExit) {
        int status = runner.applyAsInt(args);
        if (StandaloneRunProtocol.isFallbackToFullCliStatus(status)) {
            return false;
        }
        if (status == 0) {
            if (hardExitAfterRun.getAsBoolean()) {
                hardExit.accept(0);
            }
            onSuccess.run();
        } else {
            onFailure.accept(status);
        }
        return true;
    }
}
