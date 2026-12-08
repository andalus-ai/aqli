package tech.kayys.aqli.cli.commands.features.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FeatureLegacyMigrationServiceTest {
    @TempDir
    Path tempDir;

    @Test
    void discoversSortedLegacyJarsAndProcessesOnlyReadablePreferredJars() throws IOException {
        Path source = Files.createDirectory(tempDir.resolve("legacy"));
        Path target = Files.createDirectory(tempDir.resolve("extensions"));
        Files.createFile(source.resolve("z.jar"));
        Files.createFile(source.resolve("a.jar"));
        Files.createFile(source.resolve("ignore.txt"));

        List<String> processed = new ArrayList<>();
        var result = FeatureLegacyMigrationService.execute(
                new FeatureLegacyMigrationService.Request(source, target, null, true, "status"),
                operations(processed, List.of("readable", "broken")));

        assertEquals(FeatureLegacyMigrationService.State.READY, result.state());
        assertEquals(List.of("readable"), result.preferredJars());
        assertEquals(List.of("a.jar", "z.jar"), result.operations());
        assertEquals(List.of("a.jar", "z.jar"), processed);
    }

    @Test
    void forwardsRequestAndPreferredInventoryToMigrationCallback() throws IOException {
        Path source = Files.createDirectory(tempDir.resolve("legacy"));
        Path target = Files.createDirectory(tempDir.resolve("extensions"));
        Files.createFile(source.resolve("one.jar"));
        var request = new FeatureLegacyMigrationService.Request(source, target, "one", false, "finalize");
        List<String> observed = new ArrayList<>();

        FeatureLegacyMigrationService.execute(request, new FeatureLegacyMigrationService.Operations<>(
                Path::toAbsolutePath,
                path -> path.toString().endsWith(".jar"),
                ignored -> List.of("preferred"),
                ignored -> true,
                (jar, context) -> {
                    observed.add(context.request().target() + ":" + context.request().dryRun()
                            + ":" + context.request().backupReason() + ":" + context.preferredJars());
                    return jar.getFileName().toString();
                }));

        assertEquals(List.of("one:false:finalize:[preferred]"), observed);
    }

    @Test
    void returnsSameDirectoryStateBeforeFilesystemInspection() throws IOException {
        Path directory = Files.createDirectory(tempDir.resolve("same"));
        List<String> processed = new ArrayList<>();

        var result = FeatureLegacyMigrationService.execute(
                new FeatureLegacyMigrationService.Request(directory, directory, null, true, "status"),
                operations(processed, List.of()));

        assertEquals(FeatureLegacyMigrationService.State.SAME_DIRECTORY, result.state());
        assertTrue(result.operations().isEmpty());
        assertTrue(processed.isEmpty());
    }

    @Test
    void distinguishesMissingAndInvalidRoots() throws IOException {
        Path sourceFile = Files.createFile(tempDir.resolve("legacy-file.jar"));
        Path target = Files.createDirectory(tempDir.resolve("extensions"));
        var missing = FeatureLegacyMigrationService.execute(
                new FeatureLegacyMigrationService.Request(tempDir.resolve("missing"), target, null, true, "status"),
                operations(new ArrayList<>(), List.of()));
        var invalid = FeatureLegacyMigrationService.execute(
                new FeatureLegacyMigrationService.Request(sourceFile, target, null, true, "status"),
                operations(new ArrayList<>(), List.of()));
        var missingTarget = FeatureLegacyMigrationService.execute(
                new FeatureLegacyMigrationService.Request(target, tempDir.resolve("missing-target"), null, true, "status"),
                operations(new ArrayList<>(), List.of()));

        assertEquals(FeatureLegacyMigrationService.State.SOURCE_MISSING, missing.state());
        assertEquals(FeatureLegacyMigrationService.State.SOURCE_NOT_DIRECTORY, invalid.state());
        assertEquals(FeatureLegacyMigrationService.State.TARGET_MISSING, missingTarget.state());
    }

    @Test
    void doesNotInspectPreferredJarsWhenTargetIsNotADirectory() throws IOException {
        Path source = Files.createDirectory(tempDir.resolve("legacy"));
        Path target = Files.createFile(tempDir.resolve("target-file"));
        List<String> inspections = new ArrayList<>();
        var operations = new FeatureLegacyMigrationService.Operations<String, String>(
                Path::toAbsolutePath,
                path -> path.toString().endsWith(".jar"),
                ignored -> {
                    inspections.add("preferred");
                    return List.of();
                },
                ignored -> true,
                (jar, context) -> jar.toString());

        var result = FeatureLegacyMigrationService.execute(
                new FeatureLegacyMigrationService.Request(source, target, null, true, "status"), operations);

        assertEquals(FeatureLegacyMigrationService.State.TARGET_MISSING, result.state());
        assertTrue(inspections.isEmpty());
        assertFalse(result.state() == FeatureLegacyMigrationService.State.READY);
    }

    private FeatureLegacyMigrationService.Operations<String, String> operations(
            List<String> processed, List<String> preferred) {
        return new FeatureLegacyMigrationService.Operations<>(
                Path::toAbsolutePath,
                path -> path.toString().endsWith(".jar"),
                ignored -> preferred,
                value -> !"broken".equals(value),
                (jar, context) -> {
                    String name = jar.getFileName().toString();
                    processed.add(name);
                    return name;
                });
    }
}
