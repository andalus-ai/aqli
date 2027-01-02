package tech.kayys.aqli.cli.commands.text;

import java.util.List;
import java.util.concurrent.Callable;

import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import tech.kayys.aqli.sdk.capability.text.TextGenerationMessage;
import tech.kayys.aqli.sdk.capability.text.TextGenerationParameters;
import tech.kayys.aqli.sdk.capability.text.TextGenerationRequest;
import tech.kayys.aqli.sdk.core.AqliChatService;
import tech.kayys.aqli.sdk.runtime.AqliRuntime;
import io.quarkus.arc.Unremovable;

/** Typed text-generation CLI adapter, separate from the legacy flat run command. */
@Dependent
@Unremovable
@Command(name = "text", description = "Generate text with a model", mixinStandardHelpOptions = true)
public final class RunTextCommand implements Callable<Integer> {

    @Option(names = { "-m", "--model" }, required = true, description = "Model ID for text generation")
    String model;

    @Option(names = { "-p", "--prompt" }, required = true, description = "Input prompt")
    String prompt;

    @Option(names = "--temperature", defaultValue = "0.2", description = "Sampling temperature")
    double temperature;

    @Option(names = "--top-p", defaultValue = "0.9", description = "Top-p sampling")
    double topP;

    @Option(names = "--top-k", defaultValue = "40", description = "Top-k sampling")
    int topK;

    @Option(names = "--repeat-penalty", defaultValue = "1.1", description = "Repeat penalty")
    double repeatPenalty;

    @Option(names = "--max-tokens", defaultValue = "2048", description = "Maximum tokens to generate")
    int maxTokens;

    @Option(names = "--json-mode", description = "Request JSON-formatted text output")
    boolean jsonMode;

    @Option(names = "--grammar", description = "GBNF grammar string")
    String grammar;

    private final AqliRuntime sdk;
    private final AqliChatService chatService;

    @Inject
    public RunTextCommand(AqliRuntime sdk) {
        this(sdk, new AqliChatService());
    }

    RunTextCommand(AqliRuntime sdk, AqliChatService chatService) {
        this.sdk = java.util.Objects.requireNonNull(sdk, "sdk");
        this.chatService = java.util.Objects.requireNonNull(chatService, "chatService");
    }

    @Override
    public Integer call() {
        TextGenerationRequest request = request();
        try {
            var response = chatService.generateText(sdk, request).await().indefinitely();
            System.out.println(response.content());
            return 0;
        } catch (RuntimeException error) {
            throw new IllegalStateException("Text generation failed for model '" + request.model() + "'", error);
        }
    }

    TextGenerationRequest request() {
        TextGenerationParameters parameters = new TextGenerationParameters(
                temperature,
                topP,
                topK,
                maxTokens,
                repeatPenalty,
                null,
                null,
                jsonMode,
                grammar,
                List.of());
        return new TextGenerationRequest(
                model,
                List.of(TextGenerationMessage.user(prompt)),
                parameters);
    }
}
