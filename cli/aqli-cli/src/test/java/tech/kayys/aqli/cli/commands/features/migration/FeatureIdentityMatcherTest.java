package tech.kayys.aqli.cli.commands.features.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FeatureIdentityMatcherTest {
    @Test
    void rejectsFilenameOnlyMatches() {
        var result = FeatureIdentityMatcher.bestMatch(
                Set.of("filename:legacy.jar"),
                List.of(new FeatureIdentityMatcher.Candidate<>("preferred", Set.of("filename:legacy.jar"))));

        assertTrue(result.isEmpty());
    }

    @Test
    void choosesMostSpecificMatchAndSortsReasons() {
        var weaker = new FeatureIdentityMatcher.Candidate<>(
                "weaker", Set.of("extension_id:demo", "filename:demo.jar"));
        var stronger = new FeatureIdentityMatcher.Candidate<>(
                "stronger", Set.of("extension_id:demo", "provider_class:demo.Provider", "sha256:abc"));
        Set<String> source = new LinkedHashSet<>(
                List.of("provider_class:demo.Provider", "extension_id:demo", "sha256:abc", "filename:demo.jar"));

        var result = FeatureIdentityMatcher.bestMatch(source, List.of(weaker, stronger)).orElseThrow();

        assertEquals("stronger", result.value());
        assertEquals(
                List.of("extension_id:demo", "provider_class:demo.Provider", "sha256:abc"),
                result.reasons());
    }

    @Test
    void preservesFirstCandidateWhenMatchStrengthTies() {
        var first = new FeatureIdentityMatcher.Candidate<>("first", Set.of("extension_id:demo"));
        var second = new FeatureIdentityMatcher.Candidate<>("second", Set.of("extension_id:demo"));

        var result = FeatureIdentityMatcher.bestMatch(
                Set.of("extension_id:demo"), List.of(first, second)).orElseThrow();

        assertEquals("first", result.value());
        assertFalse(result.reasons().isEmpty());
    }

    @Test
    void returnsEmptyForMissingClaimsOrCandidates() {
        assertTrue(FeatureIdentityMatcher.bestMatch(
                Set.of(), List.of(new FeatureIdentityMatcher.Candidate<>("candidate", Set.of("extension_id:demo"))))
                .isEmpty());
        assertTrue(FeatureIdentityMatcher.bestMatch(
                Set.of("extension_id:demo"), List.of()).isEmpty());
    }
}
