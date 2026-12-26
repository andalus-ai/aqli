package tech.kayys.aqli.provider.litert;

import org.junit.jupiter.api.Test;
import tech.kayys.aqli.spi.Message;
import tech.kayys.aqli.spi.inference.InferenceRequest;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Opt-in end-to-end generation test for the official LiteRT-LM JVM runtime.
 *
 * <p>Set {@code AQLI_LITERTLM_MODEL_PATH} to a locally provisioned .litertlm
 * artifact. The test never downloads a model and always requests the CPU
 * backend; it is skipped when no model path is configured.</p>
 */
class LiteRTLmJvmIntegrationTest {

    @Test
    void generatesTextWithOfficialJvmRuntimeOnCpu() throws Exception {
        String configuredPath = System.getenv("AQLI_LITERTLM_MODEL_PATH");
        if (configuredPath == null || configuredPath.isBlank()) {
            configuredPath = System.getProperty("aqli.litertlm.model-path");
        }
        assumeTrue(configuredPath != null && !configuredPath.isBlank(),
                "Set AQLI_LITERTLM_MODEL_PATH to run the LiteRT-LM CPU integration test");

        Path modelPath = Path.of(configuredPath).toAbsolutePath();
        assertTrue(Files.isRegularFile(modelPath), "LiteRT-LM model does not exist: " + modelPath);
        assertTrue(Files.size(modelPath) > 0, "LiteRT-LM model is empty: " + modelPath);
        assertTrue(modelPath.getFileName().toString().toLowerCase().endsWith(".litertlm"),
                "Expected a .litertlm artifact: " + modelPath);
        assertTrue(LiteRTLmJvmBridge.available(),
                "The official LiteRT-LM JVM runtime is not available on the test runtime classpath");

        String previousBackend = System.getProperty(LiteRTLmJvmBridge.BACKEND_PROPERTY);
        System.setProperty(LiteRTLmJvmBridge.BACKEND_PROPERTY, "CPU");
        try (LiteRTInferenceRunner runner = new LiteRTInferenceRunner(null, modelPath, null, false, 4)) {
            runner.initialize();

            LiteRTExecutionStatus status = runner.executionStatus();
            assertEquals("OFFICIAL_LITERTLM_JVM", status.executionProvider(),
                    "The test must exercise the official LiteRT-LM JVM path");
            assertEquals("CPU", status.selectedBackend(),
                    "The test explicitly requests CPU execution");

            StringBuilder generated = new StringBuilder();
            InferenceRequest request = InferenceRequest.builder()
                    .requestId("litertlm-cpu-integration")
                    .model(modelPath.getFileName().toString())
                    .message(Message.user("Reply with one short greeting."))
                    .temperature(0.0d)
                    .topK(1)
                    .topP(1.0d)
                    .maxTokens(16)
                    .build();

            runner.generate(request, generated::append);

            assertFalse(generated.toString().isBlank(),
                    "LiteRT-LM completed without producing any text");
        } finally {
            if (previousBackend == null) {
                System.clearProperty(LiteRTLmJvmBridge.BACKEND_PROPERTY);
            } else {
                System.setProperty(LiteRTLmJvmBridge.BACKEND_PROPERTY, previousBackend);
            }
        }
    }
}
