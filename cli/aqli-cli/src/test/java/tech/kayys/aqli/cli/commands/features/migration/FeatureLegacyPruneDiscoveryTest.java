package tech.kayys.aqli.cli.commands.features.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FeatureLegacyPruneDiscoveryTest {
    @TempDir
    Path temp;

    @Test
    void discoversTopLevelJarsInDeterministicOrderAndFiltersUnreadablePreferredJars() throws Exception {
        Path source = Files.createDirectory(temp.resolve("legacy"));
        Path target = Files.createDirectory(temp.resolve("preferred"));
        Files.createFile(source.resolve("z.jar"));
        Files.createFile(source.resolve("a.jar"));
        Files.createFile(source.resolve("ignored.zip"));
        Files.createDirectory(source.resolve("nested"));
        Files.createFile(source.resolve("nested/not-top-level.jar"));
        Files.createFile(target.resolve("broken.jar"));
        Files.createFile(target.resolve("valid.jar"));
        List<Path> inspected = new ArrayList<>();

        var result = FeatureLegacyPruneDiscovery.discover(
                new FeatureLegacyPruneDiscovery.Request(source, target),
                new FeatureLegacyPruneDiscovery.Operations<>(
                        path -> {
                            inspected.add(path);
                            return path.getFileName().toString();
                        },
                        name -> name.equals("valid.jar"),
                        path -> path.getFileName().toString().endsWith(".jar")));

        assertEquals(FeatureLegacyPruneDiscovery.Status.READY, result.status());
        assertEquals(List.of("valid.jar"), result.preferredJars());
        assertEquals(List.of(source.resolve("a.jar").toAbsolutePath().normalize(),
                source.resolve("z.jar").toAbsolutePath().normalize()), result.legacyJars());
        assertEquals(2, inspected.size());
    }

    @Test
    void doesNotInspectPreferredInventoryWhenTargetIsMissing() throws Exception {
        Path source = Files.createDirectory(temp.resolve("legacy"));
        AtomicInteger inspections = new AtomicInteger();

        var result = FeatureLegacyPruneDiscovery.discover(
                new FeatureLegacyPruneDiscovery.Request(source, temp.resolve("missing")),
                new FeatureLegacyPruneDiscovery.Operations<>(
                        path -> {
                            inspections.incrementAndGet();
                            return path;
                        },
                        path -> true,
                        path -> true));

        assertEquals(FeatureLegacyPruneDiscovery.Status.TARGET_MISSING, result.status());
        assertEquals(0, inspections.get());
        assertTrue(result.legacyJars().isEmpty());
    }

    @Test
    void reportsSameDirectoryBeforeCheckingDirectoryExistence() throws Exception {
        Path absent = temp.resolve("absent");
        var result = FeatureLegacyPruneDiscovery.discover(
                new FeatureLegacyPruneDiscovery.Request(absent, absent),
                operations());

        assertEquals(FeatureLegacyPruneDiscovery.Status.SAME_DIRECTORY, result.status());
    }

    @Test
    void reportsMissingAndNonDirectorySources() throws Exception {
        var missing = FeatureLegacyPruneDiscovery.discover(
                new FeatureLegacyPruneDiscovery.Request(temp.resolve("missing"), temp),
                operations());
        Path file = Files.createFile(temp.resolve("source-file"));
        var notDirectory = FeatureLegacyPruneDiscovery.discover(
                new FeatureLegacyPruneDiscovery.Request(file, temp),
                operations());

        assertEquals(FeatureLegacyPruneDiscovery.Status.SOURCE_MISSING, missing.status());
        assertEquals(FeatureLegacyPruneDiscovery.Status.SOURCE_NOT_DIRECTORY, notDirectory.status());
    }

    private static FeatureLegacyPruneDiscovery.Operations<Path> operations() {
        return new FeatureLegacyPruneDiscovery.Operations<>(path -> path, path -> true,
                path -> path.getFileName().toString().endsWith(".jar"));
    }
}
