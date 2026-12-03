package tech.kayys.aqli.cli.commands.features.migration;

/**
 * Pure decision policy for a single legacy extension migration candidate.
 *
 * <p>Filesystem inspection and mutations stay with the migration use case. This
 * policy receives the facts already established by that use case and decides
 * whether the candidate should be kept, skipped, copied, or replaced.</p>
 */
public final class FeatureMigrationDecisionPolicy {
    private FeatureMigrationDecisionPolicy() {
    }

    public static Decision decide(
            boolean targetExists,
            boolean sameContent,
            boolean force,
            boolean noBackup) {
        if (targetExists && sameContent) {
            return new Decision(Action.KEEP, false);
        }
        if (targetExists && !force) {
            return new Decision(Action.SKIP_CONFLICT, false);
        }
        if (targetExists) {
            return new Decision(Action.REPLACE, !noBackup);
        }
        return new Decision(Action.COPY, false);
    }

    public enum Action {
        KEEP,
        SKIP_CONFLICT,
        COPY,
        REPLACE
    }

    public record Decision(Action action, boolean wouldBackup) {
        public Decision {
            if (action == null) {
                throw new IllegalArgumentException("action must not be null");
            }
            if (wouldBackup && action != Action.REPLACE) {
                throw new IllegalArgumentException("only replacement decisions can request a backup");
            }
        }
    }
}
