package tech.kayys.aqli.sdk.api;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import tech.kayys.aljabr.spi.model.ModelInfo;

/**
 * Public, transport-neutral inference client contract.
 *
 * <p>Implementations may execute in-process or communicate with a remote AQLI
 * service. Transport selection and runtime composition are implementation
 * details; the request and result contract remains the same.</p>
 */
public interface AqliClient extends AutoCloseable {
    GenerationResult generate(String prompt);
    GenerationResult generate(GenerationRequest request);
    GenerationStream generateStream(String prompt);
    List<GenerationResult> generateBatch(List<String> prompts);
    float[] embed(String text);
    List<float[]> embedBatch(List<String> texts);
    ModelInfo modelInfo();
    boolean supports(Feature feature);

    /** Returns {@code true} if this client supports every listed feature. */
    default boolean supportsAll(Feature... features) {
        java.util.Objects.requireNonNull(features, "features");
        for (Feature feature : features) {
            if (!supports(java.util.Objects.requireNonNull(feature, "feature"))) {
                return false;
            }
        }
        return true;
    }

    @Override
    void close();

    /**
     * Resolve the optional implementation module's builder through the SDK
     * provider SPI. The API artifact itself has no transport/runtime dependency.
     */
    static Builder builder() {
        return java.util.ServiceLoader.load(AqliClientProvider.class)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No AqliClientProvider is available. Add an AQLI SDK implementation, "
                        + "such as the local or remote SDK adapter."))
                .createBuilder();
    }

    /** Returns {@code true} if at least one {@link AqliClientProvider} is on the classpath. */
    static boolean isProviderAvailable() {
        return java.util.ServiceLoader.load(AqliClientProvider.class).findFirst().isPresent();
    }

    enum Feature {
        KV_CACHE,
        SPECULATIVE_DECODING,
        MULTIMODAL,
        FLASH_ATTENTION,
        QUANTIZATION_INT8,
        QUANTIZATION_FP16,
        STREAMING,
        BATCH_INFERENCE
    }

    record GenerationRequest(
            String prompt,
            int maxTokens,
            float temperature,
            float topP,
            List<String> stopTokens) {
        public static final int DEFAULT_MAX_TOKENS = 512;
        public static final float DEFAULT_TEMPERATURE = 0.7f;
        public static final float DEFAULT_TOP_P = 0.9f;

        public GenerationRequest {
            java.util.Objects.requireNonNull(prompt, "prompt");
            if (maxTokens <= 0) {
                throw new IllegalArgumentException("maxTokens must be positive, got " + maxTokens);
            }
            if (!Float.isFinite(temperature) || temperature < 0.0f) {
                throw new IllegalArgumentException("temperature must be finite and >= 0, got " + temperature);
            }
            if (!Float.isFinite(topP) || topP <= 0.0f || topP > 1.0f) {
                throw new IllegalArgumentException("topP must be finite and in (0, 1], got " + topP);
            }
            if (stopTokens == null) {
                stopTokens = List.of();
            } else {
                for (String stopToken : stopTokens) {
                    java.util.Objects.requireNonNull(stopToken, "stopToken must not be null");
                }
                stopTokens = List.copyOf(stopTokens);
            }
        }

        public static GenerationRequest of(String prompt) {
            return new GenerationRequest(prompt, DEFAULT_MAX_TOKENS, DEFAULT_TEMPERATURE, DEFAULT_TOP_P, List.of());
        }

        public static GenerationRequest of(String prompt, int maxTokens) {
            return new GenerationRequest(prompt, maxTokens, DEFAULT_TEMPERATURE, DEFAULT_TOP_P, List.of());
        }

        public static GenerationRequestBuilder builder(String prompt) {
            return new GenerationRequestBuilder(prompt);
        }
    }

    final class GenerationRequestBuilder {
        private final String prompt;
        private int maxTokens = GenerationRequest.DEFAULT_MAX_TOKENS;
        private float temperature = GenerationRequest.DEFAULT_TEMPERATURE;
        private float topP = GenerationRequest.DEFAULT_TOP_P;
        private final java.util.ArrayList<String> stopTokens = new java.util.ArrayList<>();

        private GenerationRequestBuilder(String prompt) {
            this.prompt = java.util.Objects.requireNonNull(prompt, "prompt");
        }

        public GenerationRequestBuilder maxTokens(int maxTokens) {
            this.maxTokens = maxTokens;
            return this;
        }

        public GenerationRequestBuilder temperature(float temperature) {
            this.temperature = temperature;
            return this;
        }

        public GenerationRequestBuilder topP(float topP) {
            this.topP = topP;
            return this;
        }

        public GenerationRequestBuilder stopToken(String stopToken) {
            this.stopTokens.add(java.util.Objects.requireNonNull(stopToken, "stopToken"));
            return this;
        }

        public GenerationRequestBuilder stopTokens(List<String> stopTokens) {
            java.util.Objects.requireNonNull(stopTokens, "stopTokens");
            for (String stopToken : stopTokens) {
                this.stopTokens.add(java.util.Objects.requireNonNull(stopToken, "stopToken"));
            }
            return this;
        }

        public GenerationRequest build() {
            return new GenerationRequest(prompt, maxTokens, temperature, topP, stopTokens);
        }
    }

    record GenerationResult(String text, int tokenCount, int promptTokens, long durationMs) {
        public int totalTokens() {
            return promptTokens + tokenCount;
        }

        public float tokensPerSecond() {
            return durationMs > 0 ? tokenCount * 1000f / durationMs : 0f;
        }
    }

    interface GenerationStream {
        GenerationStream onToken(Consumer<String> handler);
        GenerationStream onComplete(Consumer<GenerationResult> handler);
        GenerationStream onError(Consumer<Throwable> handler);
        CompletableFuture<GenerationResult> toFuture();
    }

    interface Builder {
        Builder model(String model);
        Builder endpoint(String endpoint);
        Builder maxTokens(int maxTokens);
        Builder temperature(float temperature);
        Builder backend(String backend);
        /** Selects the client connection transport. */
        Builder transport(ClientTransport transport);

        /**
         * @deprecated Use {@link #transport(ClientTransport)}.
         */
        @Deprecated(since = "0.2", forRemoval = false)
        Builder mode(DeploymentMode mode);
        AqliClient build();
    }
}
