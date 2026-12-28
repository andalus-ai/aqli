package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RunModelPreparationFallbackResolverTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void resolvesExistingRepositoryArtifactAndInfersProviderAndFormat() throws Exception {
        Path model = Files.createFile(temporaryDirectory.resolve("model.safetensors"));
        LocalModelIndex.Entry entry = new LocalModelIndex.Entry();
        entry.path = model.toString();
        entry.format = "safetensor";
        AtomicReference<RunModelPreparationResolver.ModelReference> requested =
                new AtomicReference<>();

        RunModelPreparationFallbackResolver.Result result = RunModelPreparationFallbackResolver.resolve(
                options(false),
                reference -> {
                    requested.set(reference);
                    return entry;
                },
                "resolved-model",
                null,
<<<<<<< HEAD
                null,
                ignored -> "safetensor",
                ignored -> "safetensor");
=======
                null);
>>>>>>> a76be94c5c9c0bf2db025bb19a6b57f61b2f34b2

        assertTrue(result.resolved());
        assertEquals(model.toAbsolutePath().toString(), result.modelId());
        assertEquals(model.toAbsolutePath().toString(), result.localPath());
        assertEquals("safetensor", result.providerId());
<<<<<<< HEAD
        assertEquals("safetensor", result.format());
=======
        assertEquals("safetensors", result.format());
>>>>>>> a76be94c5c9c0bf2db025bb19a6b57f61b2f34b2
        assertEquals("hf:org/model", requested.get().modelId());
        assertNull(requested.get().preferredFormat());
    }

    @Test
    void preservesExplicitProviderAndFormat() throws Exception {
        Path model = Files.createFile(temporaryDirectory.resolve("model.gguf"));
        LocalModelIndex.Entry entry = new LocalModelIndex.Entry();
        entry.path = model.toString();
        entry.format = "gguf";

        RunModelPreparationFallbackResolver.Result result = RunModelPreparationFallbackResolver.resolve(
                options(true),
                ignored -> entry,
                "requested-model",
                "gguf",
<<<<<<< HEAD
                "explicit-provider",
                ignored -> "inferred-provider",
                ignored -> "inferred-format");
=======
                "explicit-provider");
>>>>>>> a76be94c5c9c0bf2db025bb19a6b57f61b2f34b2

        assertTrue(result.resolved());
        assertEquals("explicit-provider", result.providerId());
        assertEquals("gguf", result.format());
    }

    @Test
    void returnsUnresolvedWhenRepositoryArtifactDoesNotExist() {
        LocalModelIndex.Entry entry = new LocalModelIndex.Entry();
        entry.path = temporaryDirectory.resolve("missing.gguf").toString();

        RunModelPreparationFallbackResolver.Result result = RunModelPreparationFallbackResolver.resolve(
                options(false),
                ignored -> entry,
                "requested-model",
                null,
<<<<<<< HEAD
                null,
                ignored -> "gguf",
                ignored -> "gguf");
=======
                null);
>>>>>>> a76be94c5c9c0bf2db025bb19a6b57f61b2f34b2

        assertFalse(result.resolved());
        assertEquals("requested-model", result.modelId());
        assertNull(result.localPath());
    }

    private static RunModelPreparationResolver.Options options(boolean providerExplicit) {
        return new RunModelPreparationResolver.Options(
                "requested-model", "hf:org/model", null, null,
                null, null, null, false, false, providerExplicit, true, List.of());
    }
}
