package tech.kayys.aqli.cli.commands.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import tech.kayys.aqli.sdk.capability.text.TextGenerationMessage;
import tech.kayys.aqli.sdk.capability.text.TextGenerationRequest;
import tech.kayys.aqli.sdk.capability.text.TextGenerationResponse;
import tech.kayys.aqli.sdk.runtime.AqliRuntime;

class RunTextCommandTest {

    @Test
    void mapsTextOptionsToTypedSdkRequest() {
        AqliRuntime sdk = mock(AqliRuntime.class);
        when(sdk.generateTextAsync(any())).thenReturn(CompletableFuture.completedFuture(
                new TextGenerationResponse("answer", "test-model", 1, 1, 1,
                        TextGenerationResponse.FinishReason.STOP)));
        RunTextCommand command = new RunTextCommand(sdk);
        command.model = "test-model";
        command.prompt = "hello";
        command.temperature = 0.4;
        command.topP = 0.8;
        command.topK = 20;
        command.repeatPenalty = 1.2;
        command.maxTokens = 256;
        command.jsonMode = true;
        command.grammar = "root ::= \"hello\"";

        assertEquals(0, command.call());

        ArgumentCaptor<TextGenerationRequest> requestCaptor =
                ArgumentCaptor.forClass(TextGenerationRequest.class);
        verify(sdk).generateTextAsync(requestCaptor.capture());
        TextGenerationRequest request = requestCaptor.getValue();
        assertEquals("test-model", request.model());
        assertEquals(TextGenerationMessage.user("hello"), request.messages().getFirst());
        assertEquals(0.4, request.parameters().temperature());
        assertEquals(0.8, request.parameters().topP());
        assertEquals(20, request.parameters().topK());
        assertEquals(256, request.parameters().maxTokens());
        assertEquals(1.2, request.parameters().repeatPenalty());
        assertTrue(request.parameters().jsonMode());
        assertEquals("root ::= \"hello\"", request.parameters().grammar());
    }
}
