package tech.kayys.aqli.sdk.capability.text;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
<<<<<<< HEAD
=======
import tech.kayys.aljabr.spi.inference.ToolCallProtocolDescriptor;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732

/** Transport-neutral text generation request. */
public record TextGenerationRequest(
        String model,
        List<TextGenerationMessage> messages,
        TextGenerationParameters parameters,
        List<TextGenerationToolDefinition> tools,
        Object toolChoice,
        Map<String, Object> metadata,
        String requestId,
        String userId,
        String sessionId,
        String traceId,
        String apiKey,
<<<<<<< HEAD
        TextGenerationContext context) {
=======
        TextGenerationContext context,
        ToolCallProtocolDescriptor toolCallProtocol) {
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732

    public TextGenerationRequest {
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("model must not be blank");
        }
        model = model.trim();
        messages = List.copyOf(Objects.requireNonNull(messages, "messages"));
        if (messages.isEmpty()) {
            throw new IllegalArgumentException("messages must not be empty");
        }
        if (messages.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("messages must not contain null entries");
        }
        parameters = parameters == null ? TextGenerationParameters.unspecified() : parameters;
        tools = tools == null ? List.of() : List.copyOf(tools);
        if (tools.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("tools must not contain null entries");
        }
        metadata = metadata == null
                ? Map.of()
                : Collections.unmodifiableMap(new HashMap<>(metadata));
    }

    /** Source-compatible constructor for requests with tools but no agentic context. */
    public TextGenerationRequest(
            String model,
            List<TextGenerationMessage> messages,
            TextGenerationParameters parameters,
            List<TextGenerationToolDefinition> tools) {
<<<<<<< HEAD
        this(model, messages, parameters, tools, null, Map.of(), null, null, null, null, null, null);
=======
        this(model, messages, parameters, tools, null, Map.of(), null, null, null, null, null, null, null);
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    }

    /** Source-compatible constructor for the original agentic-context request shape. */
    public TextGenerationRequest(
            String model,
            List<TextGenerationMessage> messages,
            TextGenerationParameters parameters,
            List<TextGenerationToolDefinition> tools,
            Object toolChoice,
            Map<String, Object> metadata,
            String requestId,
            String userId,
            String sessionId,
            String traceId) {
        this(model, messages, parameters, tools, toolChoice, metadata,
<<<<<<< HEAD
                requestId, userId, sessionId, traceId, null, null);
=======
                requestId, userId, sessionId, traceId, null, null, null);
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    }

    /** Source-compatible constructor including the API key field. */
    public TextGenerationRequest(
            String model, List<TextGenerationMessage> messages, TextGenerationParameters parameters,
            List<TextGenerationToolDefinition> tools, Object toolChoice, Map<String, Object> metadata,
            String requestId, String userId, String sessionId, String traceId, String apiKey) {
        this(model, messages, parameters, tools, toolChoice, metadata,
<<<<<<< HEAD
                requestId, userId, sessionId, traceId, apiKey, null);
=======
                requestId, userId, sessionId, traceId, apiKey, null, null);
    }

    /** Source-compatible constructor including retrieval context but no tool protocol. */
    public TextGenerationRequest(
            String model, List<TextGenerationMessage> messages, TextGenerationParameters parameters,
            List<TextGenerationToolDefinition> tools, Object toolChoice, Map<String, Object> metadata,
            String requestId, String userId, String sessionId, String traceId, String apiKey,
            TextGenerationContext context) {
        this(model, messages, parameters, tools, toolChoice, metadata,
                requestId, userId, sessionId, traceId, apiKey, context, null);
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    }

    public TextGenerationRequest(String model, List<TextGenerationMessage> messages, TextGenerationParameters parameters) {
        this(model, messages, parameters, List.of());
    }

    /**
     * Returns the typed tool-selection policy when this request uses the SDK contract.
     *
     * <p>The legacy {@link #toolChoice()} accessor remains available for
     * source and wire compatibility while callers migrate.</p>
     */
    public java.util.Optional<TextGenerationToolChoice> typedToolChoice() {
        return toolChoice instanceof TextGenerationToolChoice choice
                ? java.util.Optional.of(choice)
                : java.util.Optional.empty();
    }

    /**
     * Returns a copy of this request using the SDK-owned typed tool-selection policy.
     */
    public TextGenerationRequest withToolChoice(TextGenerationToolChoice choice) {
        return new TextGenerationRequest(
                model, messages, parameters, tools, choice, metadata,
<<<<<<< HEAD
                requestId, userId, sessionId, traceId, apiKey, context);
=======
                requestId, userId, sessionId, traceId, apiKey, context, toolCallProtocol);
    }

    /** Returns a copy carrying the explicit model-output tool-call protocol. */
    public TextGenerationRequest withToolCallProtocol(ToolCallProtocolDescriptor protocol) {
        return new TextGenerationRequest(
                model, messages, parameters, tools, toolChoice, metadata,
                requestId, userId, sessionId, traceId, apiKey, context, protocol);
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    }

    public static TextGenerationRequest of(String model, String prompt) {
        if (prompt == null || prompt.isBlank()) {
            throw new IllegalArgumentException("prompt must not be blank");
        }
        return new TextGenerationRequest(
                model,
                List.of(TextGenerationMessage.user(prompt)),
                TextGenerationParameters.unspecified());
    }
}
