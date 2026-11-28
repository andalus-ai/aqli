package tech.kayys.aqli.cli.commands.modules.report;

import org.junit.jupiter.api.Test;
import tech.kayys.aljabr.spi.model.ModelFamilyCapability;
import tech.kayys.aljabr.spi.model.ModelFamilyCapabilityMatrixEntry;
import tech.kayys.aljabr.spi.model.ModelFamilyDescriptor;
import tech.kayys.aljabr.spi.model.ModelFamilyPlugin;
import tech.kayys.aljabr.spi.model.ModelTokenizerDescriptor;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModelFamilyCapabilityReportTest {
    @Test
    void projectsCapabilityMatrixAndTotalsWithoutChangingFieldNames() {
        ModelFamilyPlugin plugin = plugin("family-a", true);
        ModelFamilyCapabilityMatrixEntry entry = ModelFamilyCapabilityMatrixEntry.from(plugin.supportReport());

        Map<String, Object> row = ModelFamilyCapabilityReport.capabilityMatrixEntry(entry);
        Map<String, Object> totals = ModelFamilyCapabilityReport.capabilityTotals(List.of(entry));

        assertEquals("family-a", row.get("id"));
        assertEquals("family-a", row.get("familyId"));
        assertEquals("optional", row.get("bundleProfile"));
        assertTrue(row.containsKey("causalLm"));
        assertTrue(row.containsKey("tokenizer"));
        assertTrue(row.containsKey("summary"));
        assertEquals(1, totals.get("families"));
        assertEquals(1L, totals.get("tokenizer"));
    }

    @Test
    void reportsReadyMissingPendingAndUndiscoveredTokenizerMetadata() {
        ModelFamilyPlugin ready = plugin("ready-family", true);
        ModelFamilyPlugin missing = plugin("missing-family", false);
        Map<String, ModelFamilyPlugin> discovered = Map.of(
                "ready-family", ready,
                "missing-family", missing);

        Map<String, Object> coverage = ModelFamilyCapabilityReport.tokenizerCoverageReport(
                discovered,
                List.of("model-family/ready-family", "missing-family", "pending-family", "unknown-family"),
                List.of("pending-family", "unknown-family"),
                Map.of("pending-family", "awaiting tokenizer metadata", "unknown-family", "external plugin pending"));

        assertEquals(4, coverage.get("familyCount"));
        assertEquals(2, coverage.get("discoveredFamilyCount"));
        assertEquals(List.of("ready-family"), coverage.get("readyFamilyIds"));
        assertEquals(List.of("pending-family", "unknown-family"), coverage.get("pendingFamilyIds"));
        assertEquals(List.of("missing-family"), coverage.get("missingFamilyIds"));
        assertEquals(List.of("unknown-family"), coverage.get("undiscoveredFamilyIds"));
        assertEquals(Map.of("pending-family", "awaiting tokenizer metadata",
                "unknown-family", "external plugin pending"), coverage.get("pendingReasons"));
        assertEquals(Map.of("hugging_face_bpe", 1), coverage.get("tokenizerKindCounts"));
    }

    @Test
    void emptyCapabilityAndTokenizerInputsProduceStableEmptyReports() {
        assertEquals(Map.of(
                "families", 0,
                "tokenizer", 0L,
                "multimodal", 0L,
                "causalLm", 0L,
                "systemPrompt", 0L,
                "moe", 0L,
                "architectureAdapterFamilies", 0L,
                "directSafetensorReady", 0L),
                ModelFamilyCapabilityReport.capabilityTotals(List.of()));
        assertEquals(0, ModelFamilyCapabilityReport.tokenizerCoverageReport(Map.of()).get("familyCount"));
    }

    private static ModelFamilyPlugin plugin(String id, boolean withTokenizer) {
        return new ModelFamilyPlugin() {
            @Override
            public ModelFamilyDescriptor descriptor() {
                return new ModelFamilyDescriptor(
                        id,
                        id,
                        List.of(id + "_model"),
                        List.of(id + "ForCausalLM"),
                        List.of(ModelFamilyCapability.CAUSAL_LM, ModelFamilyCapability.TOKENIZER),
                        Map.of("bundle_profile", "optional"));
            }

            @Override
            public List<ModelTokenizerDescriptor> tokenizerDescriptors() {
                return withTokenizer
                        ? List.of(ModelTokenizerDescriptor.huggingFaceBpe(id + "-tokenizer"))
                        : List.of();
            }
        };
    }
}
