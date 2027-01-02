package tech.kayys.aqli.cli.commands;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.ToIntFunction;

/**
 * Applies LiteRT standalone eligibility and coordinates its optional execution.
 *
 * <p>The coordinator is deliberately limited to the CLI fast-path boundary.
 * Model resolution remains with the caller and the runner retains ownership of
 * LiteRT model loading and inference.</p>
 */
final class LiteRtStandaloneRunCoordinator {

    private LiteRtStandaloneRunCoordinator() {
    }

    static boolean shouldUse(
            boolean routeReportJson,
            boolean enabled,
            String prompt,
            String providerId,
            String localPath,
            boolean simpleTextRun) {
        return LiteRtStandaloneRunPolicy.shouldUse(new LiteRtStandaloneRunPolicy.Request(
                routeReportJson,
                enabled,
                prompt,
                providerId,
                isLiteRtModelFile(localPath),
                simpleTextRun));
    }

    static boolean execute(
            boolean routeReportJson,
            boolean enabled,
            String prompt,
            String providerId,
            String localPath,
            boolean simpleTextRun,
            Function<String, String[]> argumentsBuilder,
            ToIntFunction<String[]> runner,
            Runnable onSuccess,
            IntConsumer onFailure) {
        if (!shouldUse(routeReportJson, enabled, prompt, providerId, localPath, simpleTextRun)) {
            return false;
        }
        return StandaloneLiteRtRunExecutor.execute(
                argumentsBuilder.apply(localPath),
                runner,
                onSuccess,
                onFailure);
    }

    static boolean isLiteRtModelFile(String localPath) {
        if (localPath == null || localPath.isBlank()) {
            return false;
        }
        try {
            Path path = Path.of(localPath);
            return Files.isRegularFile(path)
                    && path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".litertlm");
        } catch (Exception ignored) {
            return false;
        }
    }
}
