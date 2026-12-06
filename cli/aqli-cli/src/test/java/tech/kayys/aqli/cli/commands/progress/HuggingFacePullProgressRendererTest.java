package tech.kayys.aqli.cli.commands.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import tech.kayys.aqli.sdk.model.PullProgress;

class HuggingFacePullProgressRendererTest {

    @Test
    void rendersByteProgressWithRepositoryContext() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        HuggingFacePullProgressRenderer renderer =
                new HuggingFacePullProgressRenderer("owner/model", false, output);

        renderer.accept(PullProgress.of("downloading", "digest", 4L * 1024 * 1024, 2L * 1024 * 1024));

        assertEquals("\\r  Downloading owner/model:  50% (2/4 MB)",
                bytes.toString(StandardCharsets.UTF_8));
    }

    @Test
    void rendersStatusWhenTotalIsUnknown() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        HuggingFacePullProgressRenderer renderer =
                new HuggingFacePullProgressRenderer("owner/model", false, output);

        renderer.accept(PullProgress.of("resolving repository"));

        assertEquals("\\r  resolving repository", bytes.toString(StandardCharsets.UTF_8));
    }

    @Test
    void suppressesProgressWhenQuiet() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        HuggingFacePullProgressRenderer renderer =
                new HuggingFacePullProgressRenderer("owner/model", true, output);

        renderer.accept(PullProgress.of("downloading", "digest", 10, 5));

        assertEquals("", bytes.toString(StandardCharsets.UTF_8));
    }
}
