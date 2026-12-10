package tech.kayys.aqli.cli.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

class OpenAiSseRendererTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void preservesRequestIdAndGeneratesFallbackCompletionId() {
        assertTrue(OpenAiSseRenderer.completionId("req-123").equals("chatcmpl-req-123"));
        assertTrue(OpenAiSseRenderer.completionId("").startsWith("chatcmpl-"));
        assertTrue(OpenAiSseRenderer.completionId(null).startsWith("chatcmpl-"));
    }

    @Test
    void rendersDeltaWithJsonEscaping() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            OpenAiSseRenderer.printDelta("chatcmpl-id", "model\"name", "line\n\tbreak", output);
        }

        JsonNode payload = objectMapper.readTree(eventPayload(bytes));
        assertEquals("chatcmpl-id", payload.path("id").asText());
        assertEquals("model\"name", payload.path("model").asText());
        assertEquals("line\n\tbreak", payload.path("choices").get(0).path("delta").path("content").asText());
        assertEquals("chat.completion.chunk", payload.path("object").asText());
    }

    @Test
    void rendersTerminalEventAndDoneMarker() throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
            OpenAiSseRenderer.printFinal("chatcmpl-id", "model", output);
        }

        String[] lines = bytes.toString(StandardCharsets.UTF_8).split("\\R");
        JsonNode payload = objectMapper.readTree(lines[0].substring("data: ".length()));
        assertEquals("stop", payload.path("choices").get(0).path("finish_reason").asText());
        assertEquals("data: [DONE]", lines[1]);
    }

    private static String eventPayload(ByteArrayOutputStream bytes) {
        String line = bytes.toString(StandardCharsets.UTF_8).strip();
        return line.substring("data: ".length());
    }
}
