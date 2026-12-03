package tech.kayys.aqli.cli.commands.features.install;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FeatureInstallLockRepairServiceTest {
    @TempDir Path tempDir;

    @Test
    void repairsFullDirectoryInventoryAndRemovesStaleEntries() throws Exception {
        Path root = Files.createDirectory(tempDir.resolve("extensions"));
        Path jar = Files.writeString(root.resolve("present.jar"), "jar");
        Map<String, Object> present = entry(jar, "present-hash");
        Map<String, Map<String, Object>> existing = new LinkedHashMap<>();
        existing.put("stale.jar", entry(root.resolve("stale.jar"), "stale-hash"));
        FeatureInstallLockStore.write(root, existing, Map.of("version", "test"));

        var report = FeatureInstallLockRepairService.repair(
                List.of(root), false,
                path -> FeatureInstallLockRepairService.JarInspection.readable(present),
                null, Map.of("version", "test"));

        assertFalse(report.hasErrors());
        assertTrue(report.operations().stream().anyMatch(op -> op.action().equals("lock_remove_stale")));
        var stored = FeatureInstallLockStore.read(root);
        assertEquals(present, stored.entries().get("present.jar"));
        assertFalse(stored.entries().containsKey("stale.jar"));
    }

    @Test
    void dryRunPlansChangesWithoutWritingLockfile() throws Exception {
        Path root = Files.createDirectory(tempDir.resolve("dry-run"));
        Path jar = Files.writeString(root.resolve("new.jar"), "jar");

        var report = FeatureInstallLockRepairService.repair(
                List.of(root), true,
                path -> FeatureInstallLockRepairService.JarInspection.readable(entry(path, "new-hash")),
                null, Map.of());

        assertTrue(report.operations().stream().anyMatch(op -> op.action().equals("lock_add")
                && op.status().equals("would_change")));
        assertFalse(Files.exists(FeatureInstallLockStore.path(root)));
    }

    @Test
    void individualJarRepairDoesNotPruneUnscannedInventory() throws Exception {
        Path root = Files.createDirectory(tempDir.resolve("partial"));
        Path jar = Files.writeString(root.resolve("selected.jar"), "jar");
        Map<String, Map<String, Object>> existing = Map.of(
                "stale.jar", entry(root.resolve("stale.jar"), "stale-hash"));
        FeatureInstallLockStore.write(root, existing, Map.of());

        FeatureInstallLockRepairService.repair(
                List.of(jar), false,
                path -> FeatureInstallLockRepairService.JarInspection.readable(entry(path, "selected-hash")),
                null, Map.of());

        var stored = FeatureInstallLockStore.read(root);
        assertTrue(stored.entries().containsKey("selected.jar"));
        assertTrue(stored.entries().containsKey("stale.jar"));
    }

    @Test
    void reportsUnsupportedRootsAndUnreadableJarsWithoutLosingInventory() throws Exception {
        Path root = Files.createDirectory(tempDir.resolve("unreadable"));
        Path jar = Files.writeString(root.resolve("broken.jar"), "not-a-jar");
        Map<String, Object> previous = entry(jar, "known-hash");
        FeatureInstallLockStore.write(root, Map.of("broken.jar", previous), Map.of());

        var report = FeatureInstallLockRepairService.repair(
                List.of(jar, tempDir.resolve("missing-root")), false,
                path -> FeatureInstallLockRepairService.JarInspection.unreadable("bad archive"),
                null, Map.of());

        assertTrue(report.operations().stream().anyMatch(op -> op.action().equals("skip_unreadable")));
        assertTrue(report.operations().stream().anyMatch(op -> op.action().equals("skip_root")));
        assertEquals(previous, FeatureInstallLockStore.read(root).entries().get("broken.jar"));
    }

    private static Map<String, Object> entry(Path jar, String hash) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("filename", jar.getFileName().toString());
        entry.put("path", jar.toAbsolutePath().normalize().toString());
        entry.put("sha256", hash);
        entry.put("size_bytes", 3L);
        entry.put("providers", List.of());
        entry.put("adapter_providers", List.of());
        entry.put("model_family_providers", List.of());
        entry.put("aqli_plugin_providers", List.of());
        entry.put("pipelines", List.of());
        entry.put("model_family_ids", List.of());
        entry.put("model_family_tokenizer_kinds", List.of());
        entry.put("model_family_tokenizer_metadata_statuses", List.of());
        entry.put("model_family_tokenizer_metadata_pending_reasons", Map.of());
        entry.put("tokenizer_kinds", List.of());
        entry.put("capabilities", List.of());
        entry.put("capability_kinds", List.of());
        return entry;
    }
}
