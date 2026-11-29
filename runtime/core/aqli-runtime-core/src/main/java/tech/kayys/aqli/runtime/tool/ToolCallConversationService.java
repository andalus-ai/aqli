package tech.kayys.aqli.runtime.tool;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.smallrye.mutiny.Uni;
import tech.kayys.aqli.spi.Message;
import tech.kayys.aqli.spi.inference.InferenceRequest;
import tech.kayys.aqli.spi.inference.InferenceResponse;
import tech.kayys.aljabr.core.tool.ToolCallParseDiagnostic;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Runs a bounded, non-streaming tool-call conversation.
 *
 * <p>The service owns the request/response loop, while the injected inference
 * port owns model execution and {@link ToolCallExecutionService} owns parsing,
 * validation, authorization, resolution, and tool execution. Tool results are
 * returned to the model as TOOL messages associated with their original call
 * IDs. No model- or provider-specific behavior is introduced here.</p>
 *
 * <p>The maximum number of tool rounds is explicit at the call site. A round
 * consists of one assistant tool-call response and execution of its calls;
 * after the final permitted round, the model is invoked once more so it can
 * produce a user-facing answer.</p>
 */
public final class ToolCallConversationService {

    private final InferenceInvoker inference;
    private final ToolCallExecutionService execution;
    private final ObjectMapper objectMapper;

    public ToolCallConversationService(
            InferenceInvoker inference,
            ToolCallExecutionService execution,
            ObjectMapper objectMapper) {
        this.inference = Objects.requireNonNull(inference, "inference");
        this.execution = Objects.requireNonNull(execution, "execution");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
    }

    /**
     * Runs inference and any requested tool rounds until the model completes.
     *
     * @param request initial non-streaming request with an explicit tool protocol
     * @param trustedExecutionContext host-created context passed to tool implementations
     * @param maxToolRounds maximum number of tool-call batches permitted; zero disables tools
     */
    public Uni<ToolCallConversationResult> execute(
            InferenceRequest request,
            Map<String, Object> trustedExecutionContext,
            int maxToolRounds) {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(trustedExecutionContext, "trustedExecutionContext");
        if (request.isStreaming()) {
            return Uni.createFrom().failure(new IllegalArgumentException(
                    "Tool-call conversation orchestration currently supports non-streaming requests only"));
        }
        if (maxToolRounds < 0) {
            return Uni.createFrom().failure(new IllegalArgumentException(
                    "maxToolRounds must not be negative"));
        }
        Map<String, Object> context = java.util.Collections.unmodifiableMap(
                new java.util.HashMap<>(trustedExecutionContext));
        return run(request, context, maxToolRounds, 0, new ArrayList<>(), new ArrayList<>());
    }

    private Uni<ToolCallConversationResult> run(
            InferenceRequest request,
            Map<String, Object> trustedExecutionContext,
            int maxToolRounds,
            int completedRounds,
            List<ToolCallExecutionService.ToolCallExecution> executions,
            List<ToolCallParseDiagnostic> diagnostics) {
        return Objects.requireNonNull(inference.infer(request), "inference result")
                .flatMap(response -> continueAfterResponse(
                        request, response, trustedExecutionContext, maxToolRounds,
                        completedRounds, executions, diagnostics));
    }

    private Uni<ToolCallConversationResult> continueAfterResponse(
            InferenceRequest request,
            InferenceResponse response,
            Map<String, Object> trustedExecutionContext,
            int maxToolRounds,
            int completedRounds,
            List<ToolCallExecutionService.ToolCallExecution> executions,
            List<ToolCallParseDiagnostic> diagnostics) {
        Objects.requireNonNull(response, "inference response");
        boolean toolTurn = response.getFinishReason() == InferenceResponse.FinishReason.TOOL_CALLS
                || response.hasToolCalls();
        if (!toolTurn) {
            return Uni.createFrom().item(new ToolCallConversationResult(
                    response, completedRounds, executions, diagnostics));
        }
        if (completedRounds >= maxToolRounds) {
            return Uni.createFrom().failure(
                    new ToolCallRoundLimitException(response, maxToolRounds, completedRounds));
        }

        return execution.execute(request, response.getContent(), trustedExecutionContext)
                .flatMap(round -> {
                    if (!round.hasToolCalls()) {
                        return Uni.createFrom().failure(new ToolCallProtocolMismatchException(
                                "The model indicated a tool call, but the configured protocol parser found none"));
                    }

                    List<tech.kayys.aqli.spi.tool.ToolCall> assistantCalls = round.parsing().calls().stream()
                            .map(call -> new tech.kayys.aqli.spi.tool.ToolCall(
                                    "call_" + UUID.randomUUID(), call.name(), call.arguments(), "function"))
                            .toList();
                    List<Message> continuation = new ArrayList<>();
                    continuation.add(Message.assistantWithToolCalls(response.getContent(), assistantCalls));
                    for (int index = 0; index < round.executions().size(); index++) {
                        ToolCallExecutionService.ToolCallExecution item = round.executions().get(index);
                        continuation.add(Message.tool(
                                assistantCalls.get(index).getId(), encodeToolResult(item.result())));
                    }

                    List<ToolCallExecutionService.ToolCallExecution> allExecutions =
                            new ArrayList<>(executions);
                    allExecutions.addAll(round.executions());
                    List<ToolCallParseDiagnostic> allDiagnostics = new ArrayList<>(diagnostics);
                    allDiagnostics.addAll(round.diagnostics());

                    List<Message> fullHistory = new ArrayList<>(request.getMessages());
                    fullHistory.addAll(continuation);
                    InferenceRequest nextRequest = request.toBuilder()
                            .messages(fullHistory)
                            .streaming(false)
                            .build();
                    return run(nextRequest, trustedExecutionContext, maxToolRounds,
                            completedRounds + 1, allExecutions, allDiagnostics);
                });
    }

    private String encodeToolResult(Map<String, Object> result) {
        try {
            return objectMapper.writeValueAsString(result);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to encode tool result as a conversation message", exception);
        }
    }

    /** Port for the selected AQLI inference implementation. */
    @FunctionalInterface
    public interface InferenceInvoker {
        Uni<InferenceResponse> infer(InferenceRequest request);
    }

    /** Final model response plus the ordered tool execution history. */
    public record ToolCallConversationResult(
            InferenceResponse response,
            int toolRounds,
            List<ToolCallExecutionService.ToolCallExecution> executions,
            List<ToolCallParseDiagnostic> diagnostics) {
        public ToolCallConversationResult {
            Objects.requireNonNull(response, "response");
            if (toolRounds < 0) {
                throw new IllegalArgumentException("toolRounds must not be negative");
            }
            executions = List.copyOf(Objects.requireNonNull(executions, "executions"));
            diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "diagnostics"));
        }
    }

    /** Raised when another tool round is requested after the configured limit. */
    public static final class ToolCallRoundLimitException extends RuntimeException {
        private final InferenceResponse response;
        private final int maxToolRounds;
        private final int completedRounds;

        public ToolCallRoundLimitException(
                InferenceResponse response, int maxToolRounds, int completedRounds) {
            super("Model requested another tool round after " + completedRounds
                    + " completed rounds (limit: " + maxToolRounds + ")");
            this.response = Objects.requireNonNull(response, "response");
            this.maxToolRounds = maxToolRounds;
            this.completedRounds = completedRounds;
        }

        public InferenceResponse response() {
            return response;
        }

        public int maxToolRounds() {
            return maxToolRounds;
        }

        public int completedRounds() {
            return completedRounds;
        }
    }

    /** Raised when the model's finish state and the selected parser disagree. */
    public static final class ToolCallProtocolMismatchException extends RuntimeException {
        public ToolCallProtocolMismatchException(String message) {
            super(message);
        }
    }
}
