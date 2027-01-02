package tech.kayys.aqli.cli.commands.features.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FeatureRootScannerTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void discoversOnlyTopLevelJarFilesInStableOrder() throws IOException {
        Path root = Files.createDirectory(temporaryDirectory.resolve("extensions"));
        Files.createFile(root.resolve("zeta.jar"));
        Files.createFile(root.resolve("alpha.jar"));
        Files.createFile(root.resolve("readme.txt"));
        Path nested = Files.createDirectory(root.resolve("nested"));
        Files.createFile(nested.resolve("nested.jar"));

        List<FeatureRootScanner.RootScan> scans = FeatureRootScanner.scan(
                List.of(root), path -> path.toString().endsWith(".jar"), Path::normalize);

        assertEquals(1, scans.size());
        FeatureRootScanner.RootScan scan = scans.getFirst();
        assertTrue(scan.exists());
        assertTrue(scan.directory());
        assertFalse(scan.regularFile());
        assertEquals(List.of(root.resolve("alpha.jar"), root.resolve("zeta.jar")), scan.jarPaths());
        assertEquals("", scan.error());
    }

    @Test
    void recognizesSingleJarRootAndIgnoresRegularNonJarFiles() throws IOException {
        Path jar = Files.createFile(temporaryDirectory.resolve("single.jar"));
        Path text = Files.createFile(temporaryDirectory.resolve("notes.txt"));

        List<FeatureRootScanner.RootScan> scans = FeatureRootScanner.scan(
                List.of(jar, text), path -> path.toString().endsWith(".jar"), Path::normalize);

        assertEquals(List.of(jar), scans.get(0).jarPaths());
        assertTrue(scans.get(0).regularFile());
        assertTrue(scans.get(1).regularFile());
        assertTrue(scans.get(1).jarPaths().isEmpty());
    }

    @Test
    void preservesMissingRootsAsRootScanRecords() {
        Path missing = temporaryDirectory.resolve("missing");

        List<FeatureRootScanner.RootScan> scans = FeatureRootScanner.scan(
                List.of(missing), path -> path.toString().endsWith(".jar"), Path::normalize);

        assertEquals(1, scans.size());
        assertFalse(scans.getFirst().exists());
        assertTrue(scans.getFirst().jarPaths().isEmpty());
    }

    @Test
    void returnsEmptyForNoRoots() {
        assertTrue(FeatureRootScanner.scan(List.of(), path -> true, Path::normalize).isEmpty());
    }
}
