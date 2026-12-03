package tech.kayys.aqli.cli.commands;

import tech.kayys.aqli.cli.commands.route.GgufCliBackendOptionResolver;
import tech.kayys.aqli.cli.commands.route.GgufCliEngineOptionResolver;

/**
 * Translates resolved {@code run} command state into the standalone GGUF runner arguments.
 *
 * <p>It owns only the CLI argument context: engine/backend option precedence and the
 * projection of run options into the standalone runner contract. Route eligibility and
 * process execution remain separate responsibilities.</p>
 */
final class GgufStandaloneRunArgumentsFactory {

    private GgufStandaloneRunArgumentsFactory() {
    }

    static String[] toArgs(Request request) {
        String engine = GgufCliEngineOptionResolver.resolve(
                request.benchmark(),
                request.javaNative(),
                request.llamaCpp(),
                request.engine());
        String backend = GgufCliBackendOptionResolver.resolve(
                request.backend(),
                request.useCpu(),
                request.platform());

        return GgufStandaloneRunArguments.toArgs(new GgufStandaloneRunArguments.Options(
                request.modelFile(),
                request.modelPath(),
                request.modelId(),
                request.prompt(),
                request.maxTokens(),
                request.temperature(),
                request.topK(),
                request.topP(),
                engine,
                backend,
                request.providerId(),
                request.noBanner(),
                request.noInfo(),
                request.raw(),
                request.debugPrompt()));
    }

    record Request(
            String modelFile,
            String modelPath,
            String modelId,
            String prompt,
            int maxTokens,
            double temperature,
            int topK,
            double topP,
            boolean benchmark,
            boolean javaNative,
            boolean llamaCpp,
            String engine,
            String backend,
            boolean useCpu,
            String platform,
            String providerId,
            boolean noBanner,
            boolean noInfo,
            boolean raw,
            boolean debugPrompt) {
    }
}
