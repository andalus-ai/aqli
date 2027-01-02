package tech.kayys.aqli.sdk.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import tech.kayys.aljabr.spi.model.ModelInfo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AqliClientContractTest {

    @Test
    void generationRequestBuilderAppliesDefaultsAndCopiesStopTokens() {
        List<String> stops = new ArrayList<>(List.of("</s>"));
        AqliClient.GenerationRequest request = AqliClient.GenerationRequest.builder("Hello")
                .maxTokens(128)
                .temperature(0.2f)
                .topP(0.95f)
                .stopTokens(stops)
                .stopToken("<|end|>")
                .build();
        stops.clear();

        assertEquals("Hello", request.prompt());
        assertEquals(128, request.maxTokens());
        assertEquals(0.2f, request.temperature());
        assertEquals(0.95f, request.topP());
        assertEquals(List.of("</s>", "<|end|>"), request.stopTokens());
        assertThrows(UnsupportedOperationException.class, () -> request.stopTokens().add("x"));

        AqliClient.GenerationRequest quick = AqliClient.GenerationRequest.of("Hi", 64);
        assertEquals(64, quick.maxTokens());
        assertEquals(AqliClient.GenerationRequest.DEFAULT_TEMPERATURE, quick.temperature());
        assertEquals(AqliClient.GenerationRequest.DEFAULT_TOP_P, quick.topP());
    }

    @Test
    void generationRequestRejectsInvalidSamplingParameters() {
        assertThrows(IllegalArgumentException.class, () -> AqliClient.GenerationRequest.of("Hi", 0));
        assertThrows(IllegalArgumentException.class,
                () -> AqliClient.GenerationRequest.builder("Hi").temperature(-0.1f).build());
        assertThrows(IllegalArgumentException.class,
                () -> AqliClient.GenerationRequest.builder("Hi").temperature(Float.NaN).build());
        assertThrows(IllegalArgumentException.class,
                () -> AqliClient.GenerationRequest.builder("Hi").topP(0.0f).build());
        assertThrows(IllegalArgumentException.class,
                () -> AqliClient.GenerationRequest.builder("Hi").topP(1.1f).build());
        assertThrows(NullPointerException.class,
                () -> AqliClient.GenerationRequest.builder("Hi").stopToken(null));
    }

    @Test
    void generationResultComputesTotalTokensAndThroughput() {
        AqliClient.GenerationResult result = new AqliClient.GenerationResult("ok", 50, 20, 500);
        assertEquals(70, result.totalTokens());
        assertEquals(100.0f, result.tokensPerSecond(), 1.0e-5f);

        AqliClient.GenerationResult zeroDuration = new AqliClient.GenerationResult("ok", 5, 2, 0);
        assertEquals(0.0f, zeroDuration.tokensPerSecond());
    }

    @Test
    void supportsAllChecksEveryRequestedFeature() {
        Set<AqliClient.Feature> supported = Set.of(
                AqliClient.Feature.STREAMING, AqliClient.Feature.KV_CACHE);
        AqliClient client = new AqliClient() {
            @Override public GenerationResult generate(String prompt) { throw new UnsupportedOperationException(); }
            @Override public GenerationResult generate(GenerationRequest request) { throw new UnsupportedOperationException(); }
            @Override public GenerationStream generateStream(String prompt) { throw new UnsupportedOperationException(); }
            @Override public List<GenerationResult> generateBatch(List<String> prompts) { throw new UnsupportedOperationException(); }
            @Override public float[] embed(String text) { throw new UnsupportedOperationException(); }
            @Override public List<float[]> embedBatch(List<String> texts) { throw new UnsupportedOperationException(); }
            @Override public ModelInfo modelInfo() { return null; }
            @Override public boolean supports(Feature feature) { return supported.contains(feature); }
            @Override public void close() {}
        };

        assertTrue(client.supportsAll(AqliClient.Feature.STREAMING, AqliClient.Feature.KV_CACHE));
        assertFalse(client.supportsAll(AqliClient.Feature.STREAMING, AqliClient.Feature.MULTIMODAL));
    }
}
