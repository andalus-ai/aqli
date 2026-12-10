package tech.kayys.aqli.cli.commands;

/**
 * Shared process contract for format-specific standalone {@code aqli run}
 * execution paths.
 *
 * <p>A standalone runner returns {@link #FALLBACK_TO_FULL_CLI} only when it did not
 * handle the request and the full Picocli command should continue. Other
 * non-zero statuses represent an execution failure and must not silently
 * trigger a second inference attempt.</p>
 */
<<<<<<< HEAD
public final class StandaloneRunProtocol {

    public static final int FALLBACK_TO_FULL_CLI = 42;
=======
final class StandaloneRunProtocol {

    static final int FALLBACK_TO_FULL_CLI = 42;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732

    private StandaloneRunProtocol() {
    }

<<<<<<< HEAD
    public static boolean isFallbackToFullCliStatus(int status) {
=======
    static boolean isFallbackToFullCliStatus(int status) {
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
        return status == FALLBACK_TO_FULL_CLI;
    }
}
