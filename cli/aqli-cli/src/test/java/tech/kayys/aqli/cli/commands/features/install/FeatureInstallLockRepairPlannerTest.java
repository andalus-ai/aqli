package tech.kayys.aqli.cli.commands.features.install;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FeatureInstallLockRepairPlannerTest {
    @TempDir Path tempDir;

    @Test
    void addsMissingJarAndReturnsUpdatedInventory() {
        Path jar = tempDir.resolve("new.jar");
        Map<String, Object> entry = entry(jar, "new-hash");
        var plan = FeatureInstallLockRepairPlanner.plan(
                tempDir, tempDir.resolve(FeatureInstallLockStore.LOCKFILE), Map.of(),
                false, List.of(state(jar, entry)), "", false);

        assertTrue(plan.changed());
        assertEquals(entry, plan.entries().get("new.jar"));
        assertOperation(plan, "lock_add", "changed");
    }

    @Test
    void distinguishesMetadataRefreshFromTokenizerOnlyRefresh() {
        Path jar = tempDir.resolve("plugin.jar");
        Map<String, Object> previous = entry(jar, "same-hash");
        Map<String, Object> current = new java.util.LinkedHashMap<>(previous);
        current.put("tokenizer_kind", "sentencepiece");

        var plan = FeatureInstallLockRepairPlanner.plan(
                tempDir, tempDir.resolve(FeatureInstallLockStore.LOCKFILE),
                Map.of("plugin.jar", previous), false,
                List.of(state(jar, current)), "", false);

        assertOperation(plan, "lock_refresh_tokenizer_metadata", "changed");
        assertEquals(current, plan.entries().get("plugin.jar"));
    }

    @Test
    void refreshesChangedArtifactMetadata() {
        Path jar = tempDir.resolve("plugin.jar");
        Map<String, Object> previous = entry(jar, "old-hash");
        Map<String, Object> current = entry(jar, "new-hash");

        var plan = FeatureInstallLockRepairPlanner.plan(
                tempDir, tempDir.resolve(FeatureInstallLockStore.LOCKFILE),
                Map.of("plugin.jar", previous), false,
                List.of(state(jar, current)), "", false);

        assertOperation(plan, "lock_refresh", "changed");
        assertEquals(current, plan.entries().get("plugin.jar"));
    }

    @Test
    void enrichesSourcePackageWithoutReplacingExistingLockMetadata() {
        Path jar = tempDir.resolve("plugin.jar");
        Map<String, Object> previous = new java.util.LinkedHashMap<>(entry(jar, "same-hash"));
        previous.put("installed_at", "original-install-time");
        Map<String, Object> preserved = new java.util.LinkedHashMap<>(previous);
        preserved.put("source_package", Map.of("sha256", "package-hash"));

        var plan = FeatureInstallLockRepairPlanner.plan(
                tempDir, tempDir.resolve(FeatureInstallLockStore.LOCKFILE),
                Map.of("plugin.jar", previous), false,
                List.of(new FeatureInstallLockRepairPlanner.JarState(
                        jar, previous, entry(jar, "same-hash"), preserved, "")), "", false);

        assertTrue(plan.changed());
        assertEquals(preserved, plan.entries().get("plugin.jar"));
        assertOperation(plan, "lock_enrich_package", "changed");
    }

    @Test
    void removesStaleEntriesOnlyForFullDirectoryScans() {
        Path jar = tempDir.resolve("present.jar");
        Map<String, Object> present = entry(jar, "present-hash");
        Map<String, Object> stale = entry(tempDir.resolve("missing.jar"), "stale-hash");
        Map<String, Map<String, Object>> inventory = Map.of(
                "present.jar", present, "missing.jar", stale);

        var full = FeatureInstallLockRepairPlanner.plan(
                tempDir, tempDir.resolve(FeatureInstallLockStore.LOCKFILE),
                inventory, true, List.of(state(jar, present)), "", false);
        var partial = FeatureInstallLockRepairPlanner.plan(
                tempDir, tempDir.resolve(FeatureInstallLockStore.LOCKFILE),
                inventory, false, List.of(state(jar, present)), "", false);

        assertFalse(full.entries().containsKey("missing.jar"));
        assertOperation(full, "lock_remove_stale", "changed");
        assertTrue(partial.entries().containsKey("missing.jar"));
        assertFalse(partial.operations().stream().anyMatch(op -> op.action().equals("lock_remove_stale")));
    }

    @Test
    void unreadableJarDoesNotCauseItsExistingEntryToBeRemoved() {
        Path jar = tempDir.resolve("unreadable.jar");
        Map<String, Object> previous = entry(jar, "known-hash");
        var plan = FeatureInstallLockRepairPlanner.plan(
                tempDir, tempDir.resolve(FeatureInstallLockStore.LOCKFILE),
                Map.of("unreadable.jar", previous), true,
                List.of(FeatureInstallLockRepairPlanner.JarState.unreadable(jar, "bad archive")), "", false);

        assertEquals(previous, plan.entries().get("unreadable.jar"));
        assertOperation(plan, "skip_unreadable", "skipped");
        assertFalse(plan.operations().stream().anyMatch(op -> op.action().equals("lock_remove_stale")));
    }

    @Test
    void reportsCorruptLockRecreationAndSupportsDryRun() {
        Path jar = tempDir.resolve("new.jar");
        Map<String, Object> entry = entry(jar, "new-hash");
        var plan = FeatureInstallLockRepairPlanner.plan(
                tempDir, tempDir.resolve(FeatureInstallLockStore.LOCKFILE), Map.of(),
                false, List.of(state(jar, entry)), "lock file unreadable", true);

        assertTrue(plan.changed());
        assertOperation(plan, "lock_recreate", "would_change");
        assertOperation(plan, "lock_add", "would_change");
    }

    private static FeatureInstallLockRepairPlanner.JarState state(Path jar, Map<String, Object> entry) {
        return new FeatureInstallLockRepairPlanner.JarState(jar, entry, entry, entry, "");
    }

    private static Map<String, Object> entry(Path jar, String hash) {
        Map<String, Object> value = new java.util.LinkedHashMap<>();
        value.put("path", jar.toAbsolutePath().normalize().toString());
        value.put("sha256", hash);
        value.put("size_bytes", 12L);
        value.put("providers", List.of("provider.A"));
        value.put("adapter_providers", List.of());
        value.put("model_family_providers", List.of());
        value.put("aqli_plugin_providers", List.of());
        value.put("plugin_id", "demo");
        value.put("plugin_name", "Demo");
        value.put("plugin_version", "1.0");
        value.put("plugin_main_class", "example.Demo");
        value.put("feature_id", "demo");
        value.put("feature_name", "Demo");
        value.put("feature_version", "1.0");
        value.put("pipelines", List.of());
        value.put("model_family_ids", List.of());
        value.put("model_family_tokenizer_kinds", List.of());
        value.put("model_family_tokenizer_metadata_statuses", List.of());
        value.put("model_family_tokenizer_metadata_pending_reasons", Map.of());
        value.put("tokenizer_kind", "");
        value.put("tokenizer_kinds", List.of());
        value.put("tokenizer_metadata_status", "");
        value.put("tokenizer_metadata_pending_reason", "");
        value.put("capabilities", List.of("text"));
        value.put("capability_kinds", List.of("generation"));
        return value;
    }

    private static void assertOperation(
            FeatureInstallLockRepairPlanner.Plan plan, String action, String status) {
        assertTrue(plan.operations().stream().anyMatch(operation ->
                operation.action().equals(action) && operation.status().equals(status)),
                () -> "Expected operation " + action + " with status " + status + " but got " + plan.operations());
    }
}
