package tech.kayys.aqli.cli.commands;

/**
 * Resolves local model-index format metadata into the effective provider and
 * canonical format while preserving explicit caller choices.
 *
 * <p>Source-specific fallback policies remain with the caller.</p>
 */
final class LocalModelIndexMetadataInference {

    record Result(String providerId, String format) {
    }

    private LocalModelIndexMetadataInference() {
    }

    static Result resolve(
            LocalModelIndex.Entry entry,
            String currentProviderId,
            String currentFormat,
            boolean providerExplicit) {
        String providerId = currentProviderId;
        String format = currentFormat;

        if (entry != null && !providerExplicit) {
            String inferredProvider = providerFor(entry);
            if (inferredProvider != null && !inferredProvider.isBlank()) {
                providerId = inferredProvider;
            }
        }
        if ((format == null || format.isBlank()) && entry != null) {
            format = formatFor(entry);
        }
        return new Result(providerId, format);
    }

    static String providerFor(LocalModelIndex.Entry entry) {
        if (entry == null || entry.format == null) {
            return null;
        }
        return ModelFormatResolver.providerForFormat(entry.format);
    }

    static String formatFor(LocalModelIndex.Entry entry) {
        if (entry == null || entry.format == null || entry.format.isBlank()) {
            return null;
        }
        return ModelFormatResolver.canonicalFormat(entry.format);
    }
}
