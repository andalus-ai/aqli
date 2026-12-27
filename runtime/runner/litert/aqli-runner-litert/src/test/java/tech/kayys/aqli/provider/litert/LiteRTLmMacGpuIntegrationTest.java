package tech.kayys.aqli.provider.litert;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import tech.kayys.aqli.spi.Message;
import tech.kayys.aqli.spi.inference.InferenceRequest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Opt-in LiteRT-LM GPU generation smoke test on Apple silicon.
 * GPU selection is not proof of Metal delegate utilization.
 */
class LiteRTLmMacGpuIntegrationTest {

    @Test
    @ResourceLock("java.lang.System.properties")
    void generatesTextWithOfficialJvmGpuBackend() throws Exception {
        String configuredPath = System.getenv("AQLI_LITERTLM_MAC_GPU_MODEL_PATH");
        assumeTrue(configuredPath != null && !configuredPath.isBlank(),
                "Set AQLI_LITERTLM_MAC_GPU_MODEL_PATH to run this test");
        assumeTrue(System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac")
                        && ("aarch64".equalsIgnoreCase(System.getProperty("os.arch"))
                        || "arm64".equalsIgnoreCase(System.getProperty("os.arch"))),
                "Requires macOS on Apple silicon");

        Path modelPath = Path.of(configuredPath).toAbsolutePath();
        assertTrue(Files.isRegularFile(modelPath), "Model not found: " + modelPath);
        assertTrue(Files.size(modelPath) > 0, "Model is empty: " + modelPath);
        assertTrue(modelPath.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".litertlm"),
                "Expected a .litertlm artifact");
        assertTrue(LiteRTLmJvmBridge.available(), "Official LiteRT-LM JVM runtime unavailable");

        String previousBackend = System.getProperty(LiteRTLmJvmBridge.BACKEND_PROPERTY);
        System.setProperty(LiteRTLmJvmBridge.BACKEND_PROPERTY, "GPU");
        try (LiteRTInferenceRunner runner = new LiteRTInferenceRunner(null, modelPath, null, true, 4)) {
            runner.initialize();
            LiteRTExecutionStatus status = runner.executionStatus();
            assertEquals("OFFICIAL_LITERTLM_JVM", status.executionProvider(),
                    "Must initialize the official JVM provider");
            assertEquals("GPU", status.requestedBackend());
            assertEquals("GPU", status.selectedBackend(), "CPU fallback must not pass GPU validation");
            assertFalse(status.fallbackApplied(), "Fallback must not pass GPU validation");

            StringBuilder generated = new StringBuilder();
            InferenceRequest request = InferenceRequest.builder()
                    .requestId("litertlm-macos-gpu-integration")
                    .model(modelPath.getFileName().toString())
                    .message(Message.user("Reply with one short greeting."))
                    .temperature(0.0d)
                    .topK(1)
                    .topP(1.0d)
                    .maxTokens(16)
                    .build();
            runner.generate(request, generated::append);
            assertFalse(generated.toString().isBlank(), "No text generated");
        } finally {
            if (previousBackend == null) {
                System.clearProperty(LiteRTLmJvmBridge.BACKEND_PROPERTY);
            } else {
                System.setProperty(LiteRTLmJvmBridge.BACKEND_PROPERTY, previousBackend);
            }
        }
    }
}
