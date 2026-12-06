package tech.kayys.aqli.cli.commands.progress;

import java.io.PrintStream;
import java.util.Objects;
import java.util.function.Consumer;

import tech.kayys.aqli.sdk.model.PullProgress;

/**
 * Renders Hugging Face model-pull progress for the interactive CLI.
 *
 * <p>Pull lifecycle and progress production remain owned by the SDK. This
 * adapter only formats the progress events for terminal output.</p>
 */
public final class HuggingFacePullProgressRenderer implements Consumer<PullProgress> {

    private final String repositoryId;
    private final boolean quiet;
    private final PrintStream output;

    public HuggingFacePullProgressRenderer(String repositoryId, boolean quiet, PrintStream output) {
        this.repositoryId = Objects.requireNonNull(repositoryId, "repositoryId");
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
            output.printf("\\r  Downloading %s: %3d%% (%d/%d MB)",
                    repositoryId,
                    progress.getPercentComplete(),
                    progress.getCompleted() / 1024 / 1024,
                    progress.getTotal() / 1024 / 1024);
        } else {
            output.printf("\\r  %s", progress.getStatus());
        }
        output.flush();
    }
}
