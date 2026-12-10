package tech.kayys.aqli.cli.commands.model;

/** Immutable checkpoint and GGUF conversion configuration for a run. */
public record ModelConversionRunOptions(
        String convertMode,
        String ggufOutType,
<<<<<<< HEAD
        String ggufQuant) {
=======
        String ggufQuant,
        boolean forceGguf) {
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
}
