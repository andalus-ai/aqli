package tech.kayys.aqli.cli.commands;

import tech.kayys.aqli.safetensor.engine.route.DirectSafetensorRoutePolicy;

import java.util.Optional;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.ToIntFunction;

/**
 * Coordinates lookup, route selection, and standalone execution for the cached
 * Gemma 4 Mobile QAT LiteRT artifact.
 *
 * <p>Model-index storage and CLI option policy are supplied by the caller;
 * process-status handling is delegated to {@link StandaloneLiteRtRunExecutor}.</p>
 */
final class CachedGemma4LiteRtRunCoordinator {

    private CachedGemma4LiteRtRunCoordinator() {
    }

    record Result(boolean selected, boolean handled, String providerId) {
        static Result notSelected() {
            return new Result(false, false, null);
        }
    }

    static Result execute(
            boolean eligible,
            String modelRef,
            boolean providerExplicit,
            boolean preferAlternateRuntime,
            Function<String, Optional<String>> cachedArtifactLookup,
            Function<String, String[]> argumentsBuilder,
            ToIntFunction<String[]> runner,
            Runnable onSuccess,
            IntConsumer onFailure) {
        if (!eligible) {
            return Result.notSelected();
        }

        Optional<String> cachedArtifact = cachedArtifactLookup.apply(modelRef);
        if (cachedArtifact.isEmpty()) {
            return Result.notSelected();
        }

        String artifactPath = cachedArtifact.get();
        DirectSafetensorRoutePolicy.AlternateRuntimeSelection selection =
                DirectSafetensorRoutePolicy.selectCachedGemma4MobileQatLiteRtAlternateRuntime(
                        "safetensor",
                        artifactPath,
                        artifactPath,
                        providerExplicit,
                        preferAlternateRuntime);
        if (!selection.selected()) {
            return Result.notSelected();
        }

        boolean handled = StandaloneLiteRtRunExecutor.execute(
                argumentsBuilder.apply(selection.localPath()),
                runner,
                onSuccess,
                onFailure);
        return new Result(true, handled, selection.provider());
    }
}
