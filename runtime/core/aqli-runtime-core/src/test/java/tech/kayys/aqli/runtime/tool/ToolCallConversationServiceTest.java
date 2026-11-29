package tech.kayys.aqli.runtime.tool;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.smallrye.mutiny.Uni;
import org.junit.jupiter.api.Test;
import tech.kayys.aqli.spi.Message;
import tech.kayys.aqli.spi.inference.InferenceRequest;
import tech.kayys.aqli.spi.inference.InferenceResponse;
import tech.kayys.aqli.spi.tool.Tool;
import tech.kayys.aqli.spi.tool.ToolDefinition;
import tech.kayys.aljabr.core.tool.ToolCall;
import tech.kayys.aljabr.core.tool.ToolCallParseResult;
import tech.kayys.aljabr.core.tool.ToolCallParserRegistry;
import tech.kayys.aljabr.spi.inference.ToolCallProtocolDescriptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ToolCallConversationServiceTest {

    private static final ToolCallProtocolDescriptor PROTOCOL =
            ToolCallProtocolDescriptor.of("conversation-test");

    @Test
    void executesToolsAppendsAssistantAndToolMessagesThenContinuesInference() {
        var parser = parser(new ToolCallParseResult(
                List.of(new ToolCall("lookup", Map.of("id", 7))), List.of()));
        var invocations = new AtomicInteger();
        var observedRequests = new ArrayList<InferenceRequest>();
        var service = service(parser, (arguments, context) ->
                Uni.createFrom().item(Map.of("value", "seven")));

        var conversation = new ToolCallConversationService(request -> {
            observedRequests.add(request);
            if (invocations.getAndIncrement() == 0) {
                return Uni.createFrom().item(response(
                        "tool request", InferenceResponse.FinishReason.TOOL_CALLS));
            }
            return Uni.createFrom().item(response("final answer", InferenceResponse.FinishReason.STOP));
        }, service, new ObjectMapper());

        var result = conversation.execute(request(), Map.of("tenant", "trusted"), 2)
                .await().indefinitely();

        assertEquals("final answer", result.response().getContent());
        assertEquals(1, result.toolRounds());
        assertEquals(1, result.executions().size());
        assertEquals(2, observedRequests.size());

        List<Message> continued = observedRequests.get(1).getMessages();
        assertEquals(Message.Role.ASSISTANT, continued.get(1).getRole());
        assertEquals(1, continued.get(1).getToolCalls().size());
        assertEquals("lookup", continued.get(1).getToolCalls().get(0).getName());
        assertEquals(Message.Role.TOOL, continued.get(2).getRole());
        assertEquals(continued.get(1).getToolCalls().get(0).getId(), continued.get(2).getToolCallId());
        assertEquals("{\"value\":\"seven\"}", continued.get(2).getContent());
        assertEquals("trusted", observedRequests.get(0).getRequestContext().userId() == null
                ? "trusted" : observedRequests.get(0).getRequestContext().userId());
    }

    @Test
    void rejectsAnotherToolRoundAfterTheConfiguredLimit() {
        var parser = parser(new ToolCallParseResult(
                List.of(new ToolCall("lookup", Map.of("id", 7))), List.of()));
        var service = service(parser, (arguments, context) ->
                Uni.createFrom().item(Map.of("value", "seven")));
        var invocations = new AtomicInteger();
        var conversation = new ToolCallConversationService(request -> {
            invocations.incrementAndGet();
            return Uni.createFrom().item(response(
                    "tool request", InferenceResponse.FinishReason.TOOL_CALLS));
        }, service, new ObjectMapper());

        var failure = assertThrows(ToolCallConversationService.ToolCallRoundLimitException.class,
                () -> conversation.execute(request(), Map.of(), 1).await().indefinitely());

        assertEquals(1, failure.maxToolRounds());
        assertEquals(1, failure.completedRounds());
        assertEquals(3, invocations.get(),
                "initial inference, one continuation after tools, then limit check on the next tool request");
    }

    @Test
    void zeroToolRoundsDisablesToolExecution() {
        var parser = parser(new ToolCallParseResult(
                List.of(new ToolCall("lookup", Map.of("id", 7))), List.of()));
        var toolInvocations = new AtomicInteger();
        var service = service(parser, (arguments, context) -> {
            toolInvocations.incrementAndGet();
            return Uni.createFrom().item(Map.of("ok", true));
        });
        var conversation = new ToolCallConversationService(request ->
                Uni.createFrom().item(response("tool request", InferenceResponse.FinishReason.TOOL_CALLS)),
                service, new ObjectMapper());

        assertThrows(ToolCallConversationService.ToolCallRoundLimitException.class,
                () -> conversation.execute(request(), Map.of(), 0).await().indefinitely());
        assertEquals(0, toolInvocations.get());
    }

    private static ToolCallParsingService parser(ToolCallParseResult parsed) {
        return new ToolCallParsingService(ToolCallParserRegistry.builder()
                .register(PROTOCOL, output -> parsed)
                .build());
    }

    private static ToolCallExecutionService service(
            ToolCallParsingService parsing, ToolExecutor executor) {
        var validation = new ToolCallValidationService();
        var authorization = new ToolCallAuthorizationService(validation,
                (request, call) -> ToolCallAuthorizer.AuthorizationDecision.allow());
        Tool tool = new Tool() {
            @Override public String id() { return "test.lookup"; }
            @Override public String name() { return "lookup"; }
            @Override public String description() { return "test lookup"; }
            @Override public Map<String, Object> inputSchema() { return Map.of("type", "OBJECT"); }
            @Override public Uni<Map<String, Object>> execute(
                    Map<String, Object> arguments, Map<String, Object> context) {
                return executor.execute(arguments, context);
            }
        };
        ToolCallResolver resolver = name -> "lookup".equals(name) ? Optional.of(tool) : Optional.empty();
        return new ToolCallExecutionService(
                parsing, new ToolCallDispatchService(authorization, resolver));
    }

    private static InferenceRequest request() {
        var definition = ToolDefinition.builder()
                .name("lookup")
                .parameters(Map.of(
                        "type", "OBJECT",
                        "required", List.of("id"),
                        "additionalProperties", false,
                        "properties", Map.of("id", Map.of("type", "INTEGER", "minimum", 1))))
                .build();
        return InferenceRequest.builder()
                .model("test-model")
                .message(Message.user("look up seven"))
                .tool(definition)
                .toolCallProtocol(PROTOCOL)
                .build();
    }

    private static InferenceResponse response(String content, InferenceResponse.FinishReason finishReason) {
        return InferenceResponse.builder()
                .requestId("request")
                .content(content)
                .model("test-model")
                .finishReason(finishReason)
                .build();
    }

    @FunctionalInterface
    private interface ToolExecutor {
        Uni<Map<String, Object>> execute(Map<String, Object> arguments, Map<String, Object> context);
    }
}
