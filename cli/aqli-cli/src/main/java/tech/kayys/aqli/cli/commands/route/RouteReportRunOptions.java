package tech.kayys.aqli.cli.commands.route;

/** Immutable snapshot of route-report execution options. */
public record RouteReportRunOptions(
        boolean enabled,
        boolean allowPull,
        boolean requireLocal) {
<<<<<<< HEAD

    public boolean allowsRepositoryResolution() {
        return !enabled || allowPull;
    }
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
}
