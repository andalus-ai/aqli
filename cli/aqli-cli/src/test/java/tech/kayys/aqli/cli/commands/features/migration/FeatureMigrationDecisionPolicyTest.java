package tech.kayys.aqli.cli.commands.features.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FeatureMigrationDecisionPolicyTest {
    @Test
    void keepsAnIdenticalTargetEvenWhenForceIsEnabled() {
        var decision = FeatureMigrationDecisionPolicy.decide(true, true, true, false);

        assertEquals(FeatureMigrationDecisionPolicy.Action.KEEP, decision.action());
        assertFalse(decision.wouldBackup());
    }

    @Test
    void skipsDifferentTargetWithoutForce() {
        var decision = FeatureMigrationDecisionPolicy.decide(true, false, false, false);

        assertEquals(FeatureMigrationDecisionPolicy.Action.SKIP_CONFLICT, decision.action());
        assertFalse(decision.wouldBackup());
    }

    @Test
    void replacesDifferentTargetAndRequestsBackupByDefault() {
        var decision = FeatureMigrationDecisionPolicy.decide(true, false, true, false);

        assertEquals(FeatureMigrationDecisionPolicy.Action.REPLACE, decision.action());
        assertTrue(decision.wouldBackup());
    }

    @Test
    void replacementHonorsNoBackup() {
        var decision = FeatureMigrationDecisionPolicy.decide(true, false, true, true);

        assertEquals(FeatureMigrationDecisionPolicy.Action.REPLACE, decision.action());
        assertFalse(decision.wouldBackup());
    }

    @Test
    void copiesWhenTargetDoesNotExist() {
        var decision = FeatureMigrationDecisionPolicy.decide(false, false, false, false);

        assertEquals(FeatureMigrationDecisionPolicy.Action.COPY, decision.action());
        assertFalse(decision.wouldBackup());
    }

    @Test
    void identicalContentCannotBeKeptWhenTargetDoesNotExist() {
        var decision = FeatureMigrationDecisionPolicy.decide(false, true, true, false);

        assertEquals(FeatureMigrationDecisionPolicy.Action.COPY, decision.action());
    }
}
