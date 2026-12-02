package tech.kayys.aqli.cli.commands;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the argument vector for the GGUF standalone runner.
 *
 * <p>This is a CLI-to-runner contract only. Route eligibility and runner
 * execution remain owned by their respective policies and coordinators.</p>
 */
final class GgufStandaloneRunArguments {

    private GgufStandaloneRunArguments() {
    }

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
        if (options.prompt() != null) {\n            args.add("--prompt");\n            args.add(options.prompt());\n        }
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
            String modelFile,
            String modelPath,
            String modelId,
            String prompt,
            int maxTokens,
            double temperature,
            int topK,
            double topP,
            String engine,
            String backend,
            String providerId,
            boolean noBanner,
            boolean noInfo,
            boolean raw,
            boolean debugPrompt) {
    }
}
