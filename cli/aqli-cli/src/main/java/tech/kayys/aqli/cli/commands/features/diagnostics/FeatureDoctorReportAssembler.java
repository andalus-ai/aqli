package tech.kayys.aqli.cli.commands.features.diagnostics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Assembles the computed facts used by the extension doctor report.
 *
 * <p>Callers perform archive inspection and validation. This component only
 * aggregates those facts, scans supplied metadata claims, and creates stable
 * report sections.</p>
 */
public final class FeatureDoctorReportAssembler {

    private FeatureDoctorReportAssembler() {
    }

    public static Result assemble(
            int rootCount,
            int ignoredLegacyPathCount,
            boolean strict,
            String pipelineService,
            String adapterService,
            String modelFamilyService,
            List<JarFacts> jarFacts) {
        List<JarFacts> facts = jarFacts == null ? List.of() : List.copyOf(jarFacts);
        List<FeatureCollisionScanner.JarClaims> claims = new ArrayList<>();
        List<Map<String, Object>> jars = new ArrayList<>();
        List<FeatureDoctorSummaryCalculator.JarStatus> statuses = new ArrayList<>();

        for (JarFacts fact : facts) {
            if (fact == null) {
                continue;
            }
            if (fact.collisionClaims() != null) {
                claims.add(fact.collisionClaims());
            }
            Map<String, Object> jar = new LinkedHashMap<>(
                    fact.jar() == null ? Map.of() : fact.jar());
            if (fact.validation() != null) {
                jar.put("validation", fact.validation());
            }
            jars.add(Collections.unmodifiableMap(jar));
            statuses.add(new FeatureDoctorSummaryCalculator.JarStatus(
                    fact.validationStatus(),
                    fact.pluginInstallCandidate(),
                    fact.pluginInstallReady(),
                    fact.tokenizerLockStatus()));
        }

        FeatureCollisionScanner.Report collisions = FeatureCollisionScanner.scan(
                claims, pipelineService, adapterService, modelFamilyService);
        FeatureDoctorSummaryCalculator.Summary summary = FeatureDoctorSummaryCalculator.calculate(
                rootCount,
                statuses,
                collisions.items().size(),
                ignoredLegacyPathCount,
                strict);
        return new Result(toMap(summary), collisions, jars);
    }

    private static Map<String, Object> toMap(FeatureDoctorSummaryCalculator.Summary summary) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("roots", summary.roots());
        value.put("jars", summary.jars());
        value.put("ok", summary.ok());
        value.put("warning", summary.warning());
        value.put("error", summary.error());
        value.put("collisions", summary.collisions());
        value.put("ignored_legacy_paths", summary.ignoredLegacyPaths());
        value.put("plugin_install_candidates", summary.pluginInstallCandidates());
        value.put("plugin_install_ready", summary.pluginInstallReady());
        value.put("plugin_install_not_ready", summary.pluginInstallNotReady());
        value.put("tokenizer_lock_ok", summary.tokenizerLockOk());
        value.put("tokenizer_lock_missing", summary.tokenizerLockMissing());
        value.put("tokenizer_lock_stale", summary.tokenizerLockStale());
        return Map.copyOf(value);
    }

    public record JarFacts(
            Map<String, Object> jar,
            Map<String, Object> validation,
            String validationStatus,
            boolean pluginInstallCandidate,
            boolean pluginInstallReady,
            String tokenizerLockStatus,
            FeatureCollisionScanner.JarClaims collisionClaims) {
        public JarFacts {
            jar = jar == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(jar));
            validation = validation == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(validation));
        }
    }

    public record Result(
            Map<String, Object> summary,
            FeatureCollisionScanner.Report collisions,
            List<Map<String, Object>> jars) {
        public Result {
            summary = summary == null ? Map.of() : Map.copyOf(summary);
            collisions = collisions == null ? new FeatureCollisionScanner.Report(List.of()) : collisions;
            jars = jars == null ? List.of() : List.copyOf(jars);
        }
    }
}
