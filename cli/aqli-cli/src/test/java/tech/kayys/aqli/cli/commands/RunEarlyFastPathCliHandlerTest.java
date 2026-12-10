package tech.kayys.aqli.cli.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class RunEarlyFastPathCliHandlerTest {

    @Test
    void leavesNonSafetensorLlamaCppRequestUnchanged() {
        RunEarlyFastPathCliHandler.SafetensorConversionRequest request =
                new RunEarlyFastPathCliHandler.SafetensorConversionRequest(
                        null, "/tmp/model.gguf", null, "/tmp/model.gguf", null, null, true);

        RunEarlyFastPathCliHandler.SafetensorConversionResult result =
                RunEarlyFastPathCliHandler.prepareLlamaCppSafetensor(request);

        assertTrue(result.successful());
        assertEquals("/tmp/model.gguf", result.modelFile());
        assertEquals("/tmp/model.gguf", result.modelId());
        assertNull(result.format());
    }
}
