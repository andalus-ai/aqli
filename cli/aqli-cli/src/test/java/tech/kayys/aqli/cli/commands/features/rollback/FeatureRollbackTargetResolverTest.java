package tech.kayys.aqli.cli.commands.features.rollback;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FeatureRollbackTargetResolverTest {
    @TempDir
    Path tempDir;

    @Test
    void usesTheOnlyMatchingInstalledArtifact() throws Exception {
        Path installed = Files.createFile(tempDir.resolve("actual.jar"));
        assertEquals(installed.toAbsolutePath().normalize(),
                FeatureRollbackTargetResolver.resolve(tempDir, "extension-id", List.of(installed)));
    }

    @Test
    void resolvesAnUninstalledFilenameForRestore() {
        assertEquals(tempDir.resolve("future.jar").toAbsolutePath().normalize(),
                FeatureRollbackTargetResolver.resolve(tempDir, "future", List.of()));
    }

    @Test
    void rejectsAmbiguousMatches() throws Exception {
        Path first = Files.createFile(tempDir.resolve("first.jar"));
        Path second = Files.createFile(tempDir.resolve("second.jar"));
        assertThrows(IllegalArgumentException.class,
                () -> FeatureRollbackTargetResolver.resolve(tempDir, "shared-id", List.of(first, second)));
    }

    @Test
    void rejectsPathsOutsideTheInstallRoot() {
        Path outside = tempDir.getParent().resolve("outside.jar");
        assertThrows(IllegalArgumentException.class,
                () -> FeatureRollbackTargetResolver.resolve(tempDir, outside.toString(), List.of()));
    }

    @Test
    void rejectsBlankTargets() {
        assertThrows(IllegalArgumentException.class,
                () -> FeatureRollbackTargetResolver.resolve(tempDir, "  ", List.of()));
    }
}
