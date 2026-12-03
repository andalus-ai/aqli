package tech.kayys.aqli.cli.commands.features.backup;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class FeatureBackupStoreTest {
    @TempDir Path tempDir;
    @Test void copiesArtifactAndPersistsMetadata() throws Exception {
        Path source=tempDir.resolve("demo.jar"); Files.writeString(source,"jar-content");
        var backup=FeatureBackupStore.copy(tempDir,source,"before-install");
        assertEquals("jar-content",Files.readString(backup.path()));
        FeatureBackupStore.writeMetadata(backup,Map.of("reason",backup.reason()));
        assertEquals("before-install",FeatureBackupStore.readMetadata(backup.path()).get("reason"));
    }
    @Test void listsCanonicalAndLegacyBackupFiles() throws Exception {
        Path canonical=FeatureBackupStore.backupRoot(tempDir).resolve("demo.jar");
        Path legacy=FeatureBackupStore.legacyBackupRoot(tempDir).resolve("other.jar");
        Files.createDirectories(canonical); Files.createDirectories(legacy);
        Files.writeString(canonical.resolve("20260101--demo.jar"),"a");
        Files.writeString(legacy.resolve("20260102--other.jar"),"b");
        assertEquals(2,FeatureBackupStore.allFiles(tempDir).size());
        assertEquals(1,FeatureBackupStore.filesFor(tempDir,"demo.jar").size());
    }
    @Test void deleteRemovesArtifactAndSidecar() throws Exception {
        Path source=tempDir.resolve("demo.jar"); Files.writeString(source,"data");
        var backup=FeatureBackupStore.copy(tempDir,source,"test");
        FeatureBackupStore.writeMetadata(backup,Map.of("reason","test"));
        FeatureBackupStore.delete(backup.path());
        assertFalse(Files.exists(backup.path())); assertFalse(Files.exists(backup.metadataPath()));
    }
    @Test void refusesDeletionOutsideBackupRoots() throws Exception {
        Path outside=tempDir.resolve("important.jar"); Files.writeString(outside,"keep");
        assertThrows(java.io.IOException.class,()->FeatureBackupStore.delete(outside));
        assertTrue(Files.exists(outside));
    }
}
