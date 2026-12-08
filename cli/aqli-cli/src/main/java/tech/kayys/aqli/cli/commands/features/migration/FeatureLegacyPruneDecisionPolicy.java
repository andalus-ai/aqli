package tech.kayys.aqli.cli.commands.features.migration;

/**
 * Pure outcome policy for pruning one legacy extension artifact.
 *
 * <p>Inspection, target filtering, identity matching, backups, and filesystem
 * mutation are performed by the migration workflow. This policy only applies
 * the established facts in their original precedence order.</p>
 */
public final class FeatureLegacyPruneDecisionPolicy {
    private FeatureLegacyPruneDecisionPolicy() {
    }

    public static Decision decide(boolean readable, boolean targetMatches, boolean preferredMatchExists) {
        if (!readable) {
            return Decision.UNREADABLE;
        }
        if (!targetMatches) {
            return Decision.TARGET_FILTERED;
        }
        if (!preferredMatchExists) {
            return Decision.NO_PREFERRED_MATCH;
        }
        return Decision.ARCHIVE;
    }

    public enum Decision {
        UNREADABLE,
        TARGET_FILTERED,
        NO_PREFERRED_MATCH,
        ARCHIVE
    }
}
