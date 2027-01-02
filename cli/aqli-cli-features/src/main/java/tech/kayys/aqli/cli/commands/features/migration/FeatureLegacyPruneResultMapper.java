package tech.kayys.aqli.cli.commands.features.migration;

import java.util.List;
import java.util.Objects;

/**
 * Projects the per-artifact application result into CLI-neutral operation semantics.
 * CLI report records and path presentation remain owned by the command adapter.
 */
public final class FeatureLegacyPruneResultMapper {
    private FeatureLegacyPruneResultMapper() {
    }

    public static <T, B> Outcome<T, B> map(FeatureLegacyPruneService.Result<T, B> result) {
        Objects.requireNonNull(result, "result");
        return switch (result.status()) {
            case UNREADABLE -> outcome(Kind.ERROR, "unreadable", result, null, List.of(), null);
            case TARGET_FILTERED -> outcome(Kind.SKIPPED, "target_filter", result, null, List.of(), null);
            case NO_PREFERRED_MATCH -> outcome(
                    Kind.SKIPPED, "no_preferred_match", result, null, List.of(), null);
            case ARCHIVED -> outcome(
                    Kind.ARCHIVED, "archive", result, result.match(), result.matchReasons(), null);
            case FAILED -> outcome(Kind.ERROR, "failed", result, null, List.of(), result.error());
        };
    }

    private static <T, B> Outcome<T, B> outcome(
            Kind kind,
            String action,
            FeatureLegacyPruneService.Result<T, B> result,
            T match,
            List<String> matchReasons,
            String error) {
        return new Outcome<>(
                kind,
                action,
                result.source(),
                match,
                matchReasons,
                result.dryRun(),
                result.backup(),
                error);
    }

    public record Outcome<T, B>(
            Kind kind,
            String action,
            T source,
            T match,
            List<String> matchReasons,
            boolean dryRun,
            B backup,
            String error) {
        public Outcome {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(action, "action");
            matchReasons = matchReasons == null ? List.of() : List.copyOf(matchReasons);
        }
    }

    public enum Kind {
        SKIPPED,
        ARCHIVED,
        ERROR
    }
}
