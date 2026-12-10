package tech.kayys.aqli.cli.commands;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import tech.kayys.aqli.cli.commands.engine.EngineSelectionRunOptions;
import tech.kayys.aqli.cli.commands.route.GgufCliBackendOptionResolver;
import tech.kayys.aqli.cli.commands.route.GgufCliEngineOptionResolver;

final class GgufStandaloneRunArguments {

    private GgufStandaloneRunArguments() {
    }

    static String[] build(Request request) {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(request.engineSelectionOptions(), "engineSelectionOptions");

        List<String> args = new ArrayList<>();
        args.add("run");
        if (request.suppressBanner() || request.noBanner()) {
            args.add("--no-banner");
        }
        if (request.noInfo()) {
            args.add("--no-info");
        }
        if (request.rawOutput()) {
            args.add("--raw");
        }
        if (request.debugPrompt()) {
            args.add("--debug-prompt");
        }
        if (present(request.modelFile())) {
            add(args, "--modelFile", request.modelFile());
        } else if (present(request.modelPath())) {
            add(args, "--model-path", request.modelPath());
        } else if (present(request.modelId())) {
            add(args, "--model", request.modelId());
        }
        if (request.prompt() != null) {
            add(args, "--prompt", request.prompt());
        }
        add(args, "--max-tokens", Integer.toString(request.maxTokens()));
        add(args, "--temperature", Double.toString(request.temperature()));
        add(args, "--top-k", Integer.toString(request.topK()));
        add(args, "--top-p", Double.toString(request.topP()));

        EngineSelectionRunOptions engineOptions = request.engineSelectionOptions();
        String engine = GgufCliEngineOptionResolver.resolve(
                engineOptions.benchmark(),
                engineOptions.javaNative(),
                engineOptions.llamaCpp(),
                engineOptions.engine());
        if (present(engine)) {
            add(args, "--engine", engine);
        }
        String backend = GgufCliBackendOptionResolver.resolve(
                engineOptions.backend(),
                request.useCpu(),
                request.platform());
        if (present(backend)) {
            add(args, "--backend", backend);
        }
        add(args, "--provider", present(request.providerId()) ? request.providerId() : "gguf");
        return args.toArray(String[]::new);
    }

    private static void add(List<String> args, String option, String value) {
        args.add(option);
        args.add(value);
    }

    private static boolean present(String value) {
        return value != null && !value.isBlank();
    }

    record Request(
            boolean suppressBanner,
            boolean noBanner,
            boolean noInfo,
            boolean rawOutput,
            boolean debugPrompt,
            String modelFile,
            String modelPath,
            String modelId,
            String prompt,
            int maxTokens,
            double temperature,
            int topK,
            double topP,
            EngineSelectionRunOptions engineSelectionOptions,
            boolean useCpu,
            String platform,
            String providerId) {
    }
}
