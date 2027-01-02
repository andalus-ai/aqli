package tech.kayys.aqli.cli.commands.features.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FeatureLegacyPruneDecisionPolicyTest {
    @Test
    void unreadableArtifactTakesPrecedenceOverOtherFacts() {
        assertEquals(
                FeatureLegacyPruneDecisionPolicy.Decision.UNREADABLE,
                FeatureLegacyPruneDecisionPolicy.decide(false, false, true));
    }

    @Test
    void targetFilterTakesPrecedenceOverMissingPreferredMatch() {
        assertEquals(
                FeatureLegacyPruneDecisionPolicy.Decision.TARGET_FILTERED,
                FeatureLegacyPruneDecisionPolicy.decide(true, false, false));
    }

    @Test
    void readableMatchingArtifactWithoutPreferredIdentityIsSkipped() {
        assertEquals(
                FeatureLegacyPruneDecisionPolicy.Decision.NO_PREFERRED_MATCH,
                FeatureLegacyPruneDecisionPolicy.decide(true, true, false));
    }

    @Test
    void archivesOnlyReadableTargetMatchingArtifactsWithPreferredMatch() {
        assertEquals(
                FeatureLegacyPruneDecisionPolicy.Decision.ARCHIVE,
                FeatureLegacyPruneDecisionPolicy.decide(true, true, true));
    }
}
