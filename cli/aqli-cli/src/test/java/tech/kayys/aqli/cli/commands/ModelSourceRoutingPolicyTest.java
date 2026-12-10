package tech.kayys.aqli.cli.commands;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ModelSourceRoutingPolicyTest {

    @TempDir
    Path tempDir;

    @Test
<<<<<<< HEAD
    void recognizesRemoteProvidersCaseInsensitively() {
        assertTrue(ModelSourceRoutingPolicy.isRemoteProvider("OpenAI"));
        assertTrue(ModelSourceRoutingPolicy.isRemoteProvider("ollama"));
=======
    void recognizesRemoteProvidersCaseInsensitivelyAndWithWhitespace() {
        assertTrue(ModelSourceRoutingPolicy.isRemoteProvider("OpenAI"));
        assertTrue(ModelSourceRoutingPolicy.isRemoteProvider(" ollama "));
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
        assertFalse(ModelSourceRoutingPolicy.isRemoteProvider("onnx"));
        assertFalse(ModelSourceRoutingPolicy.isRemoteProvider(null));
        assertFalse(ModelSourceRoutingPolicy.isRemoteProvider(" "));
    }

    @Test
    void resolvesHuggingFaceRepositoriesLocallyForLocalExecution() {
        assertTrue(ModelSourceRoutingPolicy.requiresLocalHfRepositoryResolution(
                "hf:org/model", "onnx", false));
        assertTrue(ModelSourceRoutingPolicy.requiresLocalHfRepositoryResolution(
                "org/model", null, false));
    }

    @Test
    void skipsLocalResolutionForRemoteAndMcpProviders() {
        assertFalse(ModelSourceRoutingPolicy.requiresLocalHfRepositoryResolution(
                "hf:org/model", "openai", false));
        assertFalse(ModelSourceRoutingPolicy.requiresLocalHfRepositoryResolution(
<<<<<<< HEAD
=======
                "hf:org/model", " OpenAI ", false));
        assertFalse(ModelSourceRoutingPolicy.requiresLocalHfRepositoryResolution(
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
                "hf:org/model", "onnx", true));
    }

    @Test
    void ignoresNonRepositoryModelReferences() {
        assertFalse(ModelSourceRoutingPolicy.requiresLocalHfRepositoryResolution(
                "/models/model.gguf", "gguf", false));
        assertFalse(ModelSourceRoutingPolicy.requiresLocalHfRepositoryResolution(
                "custom:model", "onnx", false));
    }

    @Test
<<<<<<< HEAD
    void selectsLocalModelPathsOnlyForLocalExecutionProviders() {
        assertTrue(ModelSourceRoutingPolicy.shouldUseLocalModelPath(" ONNX ", "/models/checkpoint"));
        assertTrue(ModelSourceRoutingPolicy.shouldUseLocalModelPath("safetensor", "/models/checkpoint"));
        assertTrue(ModelSourceRoutingPolicy.shouldUseLocalModelPath("libtorch", "/models/checkpoint"));
        assertFalse(ModelSourceRoutingPolicy.shouldUseLocalModelPath("openai", "/models/checkpoint"));
        assertFalse(ModelSourceRoutingPolicy.shouldUseLocalModelPath("onnx", null));
        assertFalse(ModelSourceRoutingPolicy.shouldUseLocalModelPath(null, "/models/checkpoint"));
    }

    @Test
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    void existingLocalPathsTakePrecedenceOverRepositorySyntax() throws Exception {
        Path localDirectory = Files.createDirectory(tempDir.resolve("org-model"));
        assertFalse(ModelSourceRoutingPolicy.requiresLocalHfRepositoryResolution(
                localDirectory.toString(), "onnx", false));
    }
}
