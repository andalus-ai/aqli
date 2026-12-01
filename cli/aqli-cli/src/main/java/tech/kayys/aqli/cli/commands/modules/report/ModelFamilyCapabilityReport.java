package tech.kayys.aqli.cli.commands.modules.report;

import tech.kayys.aljabr.spi.model.ModelFamilyCapabilityMatrixEntry;
import tech.kayys.aljabr.spi.model.ModelFamilyPlugin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Builds CLI-facing projections for model-family capability and tokenizer metadata.
 *
 * <p>This class consumes the existing model-family plugin and capability contracts.
 * It does not discover plugins or make runtime capability/policy decisions.
 */
public final class ModelFamilyCapabilityReport {
    private ModelFamilyCapabilityReport() {
    }

    public static Map<String, Object> capabilityMatrixEntry(ModelFamilyCapabilityMatrixEntry entry) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("id", entry.id());
        value.put("familyId", entry.familyId());
        value.put("bundleProfile", entry.bundleProfile() != null ? entry.bundleProfile().key() : "unknown");
        value.put("causalLm", entry.causalLm());
        value.put("tokenizer", entry.tokenizer());
        value.put("multimodal", entry.multimodal());
        value.put("systemPrompt", entry.systemPrompt());
        value.put("moe", entry.moe());
        value.put("architectureAdapterPresent", entry.architectureAdapterPresent());
        value.put("directSafetensorReady", entry.directSafetensorReady());
        value.put("summary", entry.compactSummary());
        return value;
    }

    public static Map<String, Object> capabilityTotals(List<ModelFamilyCapabilityMatrixEntry> matrix) {
        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("families", matrix.size());
        totals.put("tokenizer", count(matrix, ModelFamilyCapabilityMatrixEntry::tokenizer));
        totals.put("multimodal", count(matrix, ModelFamilyCapabilityMatrixEntry::multimodal));
        totals.put("causalLm", count(matrix, ModelFamilyCapabilityMatrixEntry::causalLm));
        totals.put("systemPrompt", count(matrix, ModelFamilyCapabilityMatrixEntry::systemPrompt));
        totals.put("moe", count(matrix, ModelFamilyCapabilityMatrixEntry::moe));
        totals.put("architectureAdapterFamilies",
                count(matrix, ModelFamilyCapabilityMatrixEntry::architectureAdapterPresent));
        totals.put("directSafetensorReady", count(matrix, ModelFamilyCapabilityMatrixEntry::directSafetensorReady));
        return totals;
    }

    public static Map<String, Object> tokenizerCoverageReport(Map<String, ModelFamilyPlugin> families) {
        return tokenizerCoverageReport(families, List.copyOf(families.keySet()));
    }

    public static Map<String, Object> tokenizerCoverageReport(
            Map<String, ModelFamilyPlugin> families,
            List<String> familyIds) {
        return tokenizerCoverageReport(families, familyIds, List.of(), Map.of());
    }

    public static Map<String, Object> tokenizerCoverageReport(
            Map<String, ModelFamilyPlugin> families,
            List<String> familyIds,
            List<String> pendingMetadataFamilyIds,
            Map<String, String> pendingMetadataReasons) {
        List<String> normalizedFamilyIds = familyIds == null
                ? List.copyOf(families.keySet())
                : familyIds.stream()
                        .map(ModelFamilyCapabilityReport::normalizeFamilyId)
                        .distinct()
                        .toList();
        Set<String> normalizedPendingFamilyIds = new LinkedHashSet<>();
        if (pendingMetadataFamilyIds != null) {
            pendingMetadataFamilyIds.stream()
                    .map(ModelFamilyCapabilityReport::normalizeFamilyId)
                    .filter(id -> !id.isBlank())
                    .forEach(normalizedPendingFamilyIds::add);
        }
        Map<String, String> normalizedPendingReasons = new LinkedHashMap<>();
        if (pendingMetadataReasons != null) {
            pendingMetadataReasons.forEach((familyId, reason) -> {
                String normalizedId = normalizeFamilyId(familyId);
                if (!normalizedId.isBlank() && reason != null && !reason.isBlank()) {
                    normalizedPendingReasons.put(normalizedId, reason);
                }
            });
        }
        List<String> readyFamilyIds = new ArrayList<>();
        List<String> pendingFamilyIds = new ArrayList<>();
        List<String> missingFamilyIds = new ArrayList<>();
        List<String> undiscoveredFamilyIds = new ArrayList<>();
        Map<String, Integer> tokenizerKindCounts = new TreeMap<>();

        for (String familyId : normalizedFamilyIds) {
            boolean tokenizerMetadataPending = normalizedPendingFamilyIds.contains(familyId);
            ModelFamilyPlugin plugin = modelFamilyPluginById(families, familyId);
            if (plugin == null) {
                undiscoveredFamilyIds.add(familyId);
                if (tokenizerMetadataPending) {
                    pendingFamilyIds.add(familyId);
                }
                continue;
            }
            var report = plugin.supportReport();
            if (report.tokenizerKinds().isEmpty()) {
                if (tokenizerMetadataPending) {
                    pendingFamilyIds.add(familyId);
                } else {
                    missingFamilyIds.add(familyId);
                }
                continue;
            }
            readyFamilyIds.add(familyId);
            report.tokenizerKinds().forEach(kind -> {
                String key = kind.name().toLowerCase();
                tokenizerKindCounts.merge(key, 1, Integer::sum);
            });
        }

        Map<String, Object> coverage = new LinkedHashMap<>();
        coverage.put("familyCount", normalizedFamilyIds.size());
        coverage.put("discoveredFamilyCount", normalizedFamilyIds.size() - undiscoveredFamilyIds.size());
        coverage.put("tokenizerMetadataReadyCount", readyFamilyIds.size());
        coverage.put("tokenizerMetadataPendingCount", pendingFamilyIds.size());
        coverage.put("tokenizerMetadataMissingCount", missingFamilyIds.size());
        coverage.put("undiscoveredFamilyCount", undiscoveredFamilyIds.size());
        coverage.put("readyFamilyIds", readyFamilyIds);
        coverage.put("pendingFamilyIds", pendingFamilyIds);
        coverage.put("missingFamilyIds", missingFamilyIds);
        coverage.put("undiscoveredFamilyIds", undiscoveredFamilyIds);
        coverage.put("pendingReasons", pendingReasonsForCoverage(pendingFamilyIds, normalizedPendingReasons));
        coverage.put("tokenizerKindCounts", new LinkedHashMap<>(tokenizerKindCounts));
        return coverage;
    }

    private static Map<String, String> pendingReasonsForCoverage(
            List<String> pendingFamilyIds,
            Map<String, String> pendingMetadataReasons) {
        Map<String, String> reasons = new LinkedHashMap<>();
        for (String familyId : pendingFamilyIds) {
            String reason = pendingMetadataReasons.get(familyId);
            if (reason != null && !reason.isBlank()) {
                reasons.put(familyId, reason);
            }
        }
        return reasons;
    }

    private static long count(
            List<ModelFamilyCapabilityMatrixEntry> matrix,
            java.util.function.Predicate<ModelFamilyCapabilityMatrixEntry> test) {
        return matrix.stream().filter(test).count();
    }

    private static String normalizeFamilyId(String familyId) {
        if (familyId == null) {
            return "";
        }
        return familyId.startsWith("model-family/")
                ? familyId.substring("model-family/".length())
                : familyId;
    }

    private static ModelFamilyPlugin modelFamilyPluginById(
            Map<String, ModelFamilyPlugin> families,
            String normalizedFamilyId) {
        ModelFamilyPlugin plugin = families.get(normalizedFamilyId);
        return plugin == null ? families.get("model-family/" + normalizedFamilyId) : plugin;
    }
}
