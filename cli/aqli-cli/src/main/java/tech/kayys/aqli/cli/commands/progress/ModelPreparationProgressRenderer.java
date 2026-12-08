package tech.kayys.aqli.cli.commands.progress;

import java.io.PrintStream;
import java.util.Objects;
import java.util.function.Consumer;

import tech.kayys.aqli.cli.chat.ChatUIRenderer;
import tech.kayys.aqli.sdk.model.PullProgress;

/**
 * Renders SDK model-preparation progress for the interactive CLI.
 *
 * <p>Model preparation and progress production remain owned by the SDK. This
 * adapter only formats progress events for terminal output.</p>
 */
public final class ModelPreparationProgressRenderer implements Consumer<PullProgress> {

    private final boolean quiet;
    private final PrintStream output;

    public ModelPreparationProgressRenderer(boolean quiet, PrintStream output) {
        this.quiet = quiet;
        this.output = Objects.requireNonNull(output, "output");
    }

    @Override
    public void accept(PullProgress progress) {
        Objects.requireNonNull(progress, "progress");
        if (quiet) {
            return;
        }
        if (progress.getTotal() > 0) {
            output.printf("\r%s %s %3d%% (%d/%d MB)",
                    ChatUIRenderer.CYAN + progress.getStatus() + ChatUIRenderer.RESET,
                    progress.getProgressBar(20), progress.getPercentComplete(),
                    progress.getCompleted() / 1024 / 1024,
                    progress.getTotal() / 1024 / 1024);
        } else {
            output.print("\r" + ChatUIRenderer.CYAN
                    + progress.getStatus() + ChatUIRenderer.RESET);
        }
        output.flush();
    }
}
