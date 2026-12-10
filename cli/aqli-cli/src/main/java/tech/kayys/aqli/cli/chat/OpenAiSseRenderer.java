package tech.kayys.aqli.cli.chat;

import java.io.PrintStream;
import java.util.Objects;
import java.util.UUID;

import com.fasterxml.jackson.core.io.JsonStringEncoder;

/** Renders OpenAI-compatible streaming completion events for CLI adapters. */
public final class OpenAiSseRenderer {

    private OpenAiSseRenderer() {
    }

    public static String completionId(String requestId) {
        return "chatcmpl-" + (requestId == null || requestId.isBlank()
                ? UUID.randomUUID().toString()
                : requestId);
    }

    public static void printDelta(String id, String model, String delta, PrintStream out) {
        long created = System.currentTimeMillis() / 1000L;
        String payload = String.format(
                "{\"id\":\"%s\",\"object\":\"chat.completion.chunk\",\"created\":%d,\"model\":\"%s\",\"choices\":[{\"index\":0,\"delta\":{\"content\":\"%s\"},\"finish_reason\":null}]}",
                escapeJson(id), created, escapeJson(model), escapeJson(delta));
        Objects.requireNonNull(out, "out").println("data: " + payload);
    }

    public static void printFinal(String id, String model, PrintStream out) {
        long created = System.currentTimeMillis() / 1000L;
        String payload = String.format(
                "{\"id\":\"%s\",\"object\":\"chat.completion.chunk\",\"created\":%d,\"model\":\"%s\",\"choices\":[{\"index\":0,\"delta\":{},\"finish_reason\":\"stop\"}]}",
                escapeJson(id), created, escapeJson(model));
        PrintStream output = Objects.requireNonNull(out, "out");
        output.println("data: " + payload);
        output.println("data: [DONE]");
    }

    private static String escapeJson(String value) {
        return new String(JsonStringEncoder.getInstance().quoteAsString(value == null ? "" : value));
    }
}
