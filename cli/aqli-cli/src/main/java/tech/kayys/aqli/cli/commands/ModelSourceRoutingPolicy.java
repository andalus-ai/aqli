package tech.kayys.aqli.cli.commands;

/**
 * Applies CLI routing policy for model sources and remote execution providers.
 *
 * <p>Repository-reference parsing belongs to {@link ModelSourceResolver}; this
 * class decides whether a Hugging Face reference should be resolved locally
 * for the selected CLI provider.</p>
 */
final class ModelSourceRoutingPolicy {
    private ModelSourceRoutingPolicy() {
    }

    static boolean isRemoteProvider(String provider) {
        return ProviderIdentityPolicy.isRemote(provider);
    }

    static boolean requiresLocalHfRepositoryResolution(
            String requestedModel,
            String requestedProvider,
            boolean mcpProvider) {
        return ModelSourceResolver.classify(requestedModel).kind()
                == ModelSourceResolver.Kind.HUGGING_FACE_REPOSITORY
                && !isRemoteProvider(requestedProvider)
                && !mcpProvider;
    }
}
