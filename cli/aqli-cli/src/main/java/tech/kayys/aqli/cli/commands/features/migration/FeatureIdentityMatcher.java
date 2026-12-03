package tech.kayys.aqli.cli.commands.features.migration;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Selects the strongest preferred-installation identity match for a legacy artifact.
 *
 * <p>This is a pure policy component. Callers own identity extraction (including
 * filesystem hashing and manifest inspection) and retain the selected domain
 * object for subsequent migration or archive operations.</p>
 */
public final class FeatureIdentityMatcher {
    private FeatureIdentityMatcher() {
    }

    public static <T> Optional<Match<T>> bestMatch(
            Set<String> sourceClaims,
            List<Candidate<T>> candidates) {
        if (sourceClaims == null || sourceClaims.isEmpty() || candidates == null || candidates.isEmpty()) {
            return Optional.empty();
        }

        Match<T> best = null;
        for (Candidate<T> candidate : candidates) {
            if (candidate == null) {
                continue;
            }
            List<String> reasons = new ArrayList<>();
            for (String claim : sourceClaims) {
                if (claim != null && candidate.claims().contains(claim)) {
                    reasons.add(claim);
                }
            }
            if (reasons.isEmpty() || !hasStrongReason(reasons)) {
                continue;
            }
            reasons.sort(String::compareTo);
            Match<T> match = new Match<>(candidate.value(), reasons);
            // Preserve input order for equal-strength matches, as the legacy flow did.
            if (best == null || match.reasons().size() > best.reasons().size()) {
                best = match;
            }
        }
        return Optional.ofNullable(best);
    }

    private static boolean hasStrongReason(List<String> reasons) {
        for (String reason : reasons) {
            if (reason == null || reason.isBlank()) {
                continue;
            }
            if (reason.startsWith("sha256:") || !reason.startsWith("filename:")) {
                return true;
            }
        }
        return false;
    }

    public record Candidate<T>(T value, Set<String> claims) {
        public Candidate {
            claims = claims == null ? Set.of() : Set.copyOf(new LinkedHashSet<>(claims));
        }
    }

    public record Match<T>(T value, List<String> reasons) {
        public Match {
            reasons = reasons == null ? List.of() : List.copyOf(reasons);
        }
    }
}
