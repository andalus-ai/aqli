package tech.kayys.aqli.cli.commands;

import java.util.ArrayList;
import java.util.List;
<<<<<<< HEAD
import java.util.Objects;

import tech.kayys.aqli.cli.commands.engine.EngineSelectionRunOptions;
import tech.kayys.aqli.cli.commands.route.GgufCliBackendOptionResolver;
import tech.kayys.aqli.cli.commands.route.GgufCliEngineOptionResolver;

=======

/**
 * Builds the argument vector for the GGUF standalone runner.
 *
 * <p>This is a CLI-to-runner contract only. Route eligibility and runner
 * execution remain owned by their respective policies and coordinators.</p>
 */
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
final class GgufStandaloneRunArguments {

    private GgufStandaloneRunArguments() {
    }

<<<<<<< HEAD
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
=======
    static String[] toArgs(Options options) {
        List<String> args = new ArrayList<>();
        args.add("run");
        if (options.noBanner()) {
            args.add("--no-banner");
        }
        if (options.noInfo()) {
            args.add("--no-info");
        }
        if (options.raw()) {
            args.add("--raw");
        }
        if (options.debugPrompt()) {
            args.add("--debug-prompt");
        }
        addOption(args, "--modelFile", options.modelFile());
        if (isBlank(options.modelFile())) {
            addOption(args, "--model-path", options.modelPath());
        }
        if (isBlank(options.modelFile()) && isBlank(options.modelPath())) {
            addOption(args, "--model", options.modelId());
        }
        if (options.prompt() != null) {
            args.add("--prompt");
            args.add(options.prompt());
        }
        args.add("--max-tokens");
        args.add(Integer.toString(options.maxTokens()));
        args.add("--temperature");
        args.add(Double.toString(options.temperature()));
        args.add("--top-k");
        args.add(Integer.toString(options.topK()));
        args.add("--top-p");
        args.add(Double.toString(options.topP()));
        addOption(args, "--engine", options.engine());
        addOption(args, "--backend", options.backend());
        args.add("--provider");
        args.add(isBlank(options.providerId()) ? "gguf" : options.providerId());
        return args.toArray(String[]::new);
    }

    private static void addOption(List<String> args, String option, String value) {
        if (!isBlank(value)) {
            args.add(option);
            args.add(value);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    record Options(
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
            String modelFile,
            String modelPath,
            String modelId,
            String prompt,
            int maxTokens,
            double temperature,
            int topK,
            double topP,
<<<<<<< HEAD
            EngineSelectionRunOptions engineSelectionOptions,
            boolean useCpu,
            String platform,
            String providerId) {
=======
            String engine,
            String backend,
            String providerId,
            boolean noBanner,
            boolean noInfo,
            boolean raw,
            boolean debugPrompt) {
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    }
}
