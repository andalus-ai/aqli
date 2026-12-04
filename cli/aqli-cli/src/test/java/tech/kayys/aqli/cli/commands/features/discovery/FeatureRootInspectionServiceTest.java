package tech.kayys.aqli.cli.commands.features.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FeatureRootInspectionServiceTest {
    @TempDir
    Path tempDir;

    @Test
    void coordinatesDirectoryAndSingleJarInspectionWithoutInspectingMissingRoots() throws Exception {
        Path directory = Files.createDirectory(tempDir.resolve("extensions"));
        Path firstJar = Files.writeString(directory.resolve("first.jar"), "first");
        Path secondJar = Files.writeString(directory.resolve("second.jar"), "second");
        Path singleJar = Files.writeString(tempDir.resolve("standalone.jar"), "standalone");
        Path missing = tempDir.resolve("missing");

        List<String> calls = new ArrayList<>();
        FeatureRootInspectionService.Result<String> result = FeatureRootInspectionService.inspect(
                List.of(directory, singleJar, missing),
                path -> path.getFileName().toString().endsWith(".jar"),
                path -> path.toAbsolutePath().normalize(),
                new FeatureRootInspectionService.Handler<>() {
                    @Override
                    public String inspectJar(Path jarPath) {
                        calls.add("single:" + jarPath.getFileName());
                        return "single:" + jarPath.getFileName();
                    }

                    @Override
                    public List<String> inspectDirectory(Path root, List<Path> jarPaths) {
                        calls.add("directory:" + root.getFileName());
                        return jarPaths.stream().map(path -> "directory:" + path.getFileName()).toList();
                    }

                    @Override
                    public String directoryError(Path root, String error) {
                        return "error:" + root.getFileName();
                    }
                });

        assertEquals(List.of(
                "directory:first.jar",
                "directory:second.jar",
                "single:standalone.jar"), result.jars());
        assertEquals(List.of("directory:extensions", "single:standalone.jar"), calls);
        assertEquals(3, result.roots().size());
        assertTrue(result.roots().get(2).exists() == false);
        assertEquals(firstJar.toAbsolutePath().normalize(), result.roots().get(0).jarPaths().get(0));
        assertEquals(secondJar.toAbsolutePath().normalize(), result.roots().get(0).jarPaths().get(1));
    }
}
