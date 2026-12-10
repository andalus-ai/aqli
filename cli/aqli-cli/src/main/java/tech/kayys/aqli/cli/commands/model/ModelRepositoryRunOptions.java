package tech.kayys.aqli.cli.commands.model;

/** Immutable model repository acquisition and explicit local-import options. */
public record ModelRepositoryRunOptions(
<<<<<<< HEAD
=======
        String modelId,
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
        boolean offline,
        String branch,
        boolean importModel,
        boolean copyModel,
        boolean force) {
}
