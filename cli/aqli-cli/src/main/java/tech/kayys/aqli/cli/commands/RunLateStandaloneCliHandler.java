package tech.kayys.aqli.cli.commands;

import java.util.function.IntConsumer;
import java.util.function.ToIntFunction;

/** Executes eligible standalone LiteRT/GGUF routes and translates runner status. */
final class RunLateStandaloneCliHandler {

    private RunLateStandaloneCliHandler() {
    }

    static boolean tryLiteRt(
            boolean eligible,
            String[] args,
            ToIntFunction<String[]> runner,
            Runnable onSuccess,
            IntConsumer onFailure) {
        if (!eligible) {
            return false;
        }
        return StandaloneLiteRtRunExecutor.execute(
                args,
                runner,
                onSuccess,
                onFailure);
    }

    static boolean tryGguf(
            boolean eligible,
            String[] args,
            Runnable onSuccess,
            IntConsumer onFailure) {
        if (!eligible) {
            return false;
        }
        int status = GgufStandaloneRunner.run(args);
        if (GgufStandaloneRunner.isFallbackToFullCliStatus(status)) {
            return false;
        }
        if (status == 0) {
            if (GgufStandaloneRunner.hardExitAfterRun()) {
                GgufStandaloneRunner.hardExitProcess(0);
            }
            onSuccess.run();
            return true;
        }
        onFailure.accept(status);
        return true;
    }
}
