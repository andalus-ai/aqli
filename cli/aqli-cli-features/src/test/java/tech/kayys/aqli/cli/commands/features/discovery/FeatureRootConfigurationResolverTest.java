package tech.kayys.aqli.cli.commands.features.discovery;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class FeatureRootConfigurationResolverTest {
    @Test
    void parsesCommaAndPlatformSeparatedRootsAndPreservesFirstOccurrence() {
        String separator = java.io.File.pathSeparator;
        List<Path> roots = FeatureRootConfigurationResolver.configuredRoots(
                List.of(" ./one,./two ", "./two" + separator + "./three", "", "  "),
                path -> path.toAbsolutePath().normalize());

        assertEquals(List.of(
                Path.of("./one").toAbsolutePath().normalize(),
                Path.of("./two").toAbsolutePath().normalize(),
                Path.of("./three").toAbsolutePath().normalize()), roots);
    }

    @Test
    void combinesExtraPropertyEnvironmentAndDefaultHomeRoots() {
        List<Path> roots = FeatureRootConfigurationResolver.runtimeRoots(
                List.of("./extra"),
                "./property",
                "./environment",
                "/home/test",
                path -> path.toAbsolutePath().normalize());

        assertEquals(List.of(
                Path.of("./extra").toAbsolutePath().normalize(),
                Path.of("./property").toAbsolutePath().normalize(),
                Path.of("./environment").toAbsolutePath().normalize(),
                Path.of("/home/test/.aqli/extensions").toAbsolutePath().normalize()), roots);
    }

    @Test
    void omitsDefaultHomeWhenUnavailable() {
        List<Path> roots = FeatureRootConfigurationResolver.runtimeRoots(
                List.of(), null, null, " ", path -> path.normalize());

        assertEquals(List.of(), roots);
    }
}
