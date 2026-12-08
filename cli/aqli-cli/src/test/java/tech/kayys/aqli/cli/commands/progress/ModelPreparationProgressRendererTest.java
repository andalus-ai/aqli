package tech.kayys.aqli.cli.commands.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import tech.kayys.aqli.cli.chat.ChatUIRenderer;
import tech.kayys.aqli.sdk.model.PullProgress;

class ModelPreparationProgressRendererTest {

    @Test
    void rendersByteProgressWithStatusAndMegabyteCounts() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        ModelPreparationProgressRenderer renderer =
                new ModelPreparationProgressRenderer(false, output);
        PullProgress progress = PullProgress.of(
                "downloading", "digest", 4L * 1024 * 1024, 2L * 1024 * 1024);

        renderer.accept(progress);

        assertEquals(String.format("\r%s %s %3d%% (%d/%d MB)",
                        ChatUIRenderer.CYAN + "downloading" + ChatUIRenderer.RESET,
                        progress.getProgressBar(20), progress.getPercentComplete(), 2, 4),
                bytes.toString(StandardCharsets.UTF_8));
    }

    @Test
    void rendersStatusWhenTotalIsUnknown() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        ModelPreparationProgressRenderer renderer =
                new ModelPreparationProgressRenderer(false, output);

        renderer.accept(PullProgress.of("resolving repository"));

        assertEquals("\r" + ChatUIRenderer.CYAN + "resolving repository" + ChatUIRenderer.RESET,
                bytes.toString(StandardCharsets.UTF_8));
    }

    @Test
    void suppressesProgressWhenQuiet() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        ModelPreparationProgressRenderer renderer =
                new ModelPreparationProgressRenderer(true, output);

        renderer.accept(PullProgress.of("downloading", "digest", 10, 5));

        assertEquals("", bytes.toString(StandardCharsets.UTF_8));
    }
}
