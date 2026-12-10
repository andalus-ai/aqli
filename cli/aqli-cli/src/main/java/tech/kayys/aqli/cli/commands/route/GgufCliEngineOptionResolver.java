package tech.kayys.aqli.cli.commands.route;

/**
 * Resolves explicit GGUF engine flags into the engine hint passed to runtime routing.
 *
 * <p>This is a CLI option-precedence policy only; it does not select or validate a runtime.</p>
 */
public final class GgufCliEngineOptionResolver {

    private GgufCliEngineOptionResolver() {
    }

<<<<<<< HEAD
=======
    public static boolean isExplicit(
            boolean benchmark,
            boolean javaNative,
            boolean llamaCpp,
            String engine) {
        return benchmark
                || javaNative
                || llamaCpp
                || (engine != null && !engine.isBlank());
    }

>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    public static String resolve(
            boolean benchmark,
            boolean javaNative,
            boolean llamaCpp,
            String engine) {
        if (benchmark) {
            return "benchmark";
        }
        if (javaNative) {
            return "java";
        }
        if (llamaCpp) {
            return "llamacpp";
        }
        return engine == null ? null : engine.trim();
    }
}
