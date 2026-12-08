package tech.kayys.aqli.cli.commands.features.migration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collection;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Builds the stable identity claims used when reconciling legacy and preferred
 * extension artifacts.
 *
 * <p>Manifest and service-provider facts are supplied by the extension
 * inspector. This component adds path-derived claims and composes the facts
 * into one namespaced claim set; match selection remains owned by
 * {@link FeatureIdentityMatcher}.</p>
 */
public final class FeatureMigrationIdentityClaims {
    private FeatureMigrationIdentityClaims() {
    }

    public static Set<String> extract(
            Path artifact,
            String extensionId,
            Collection<String> providers,
            Collection<String> adapterProviders,
            Collection<Capability> capabilities) {
        Set<String> claims = new LinkedHashSet<>();
        addPathClaims(claims, artifact);
        add(claims, "extension_id", extensionId);

        addAll(claims, "provider_class", providers);
        addAll(claims, "adapter_provider_class", adapterProviders);

        if (capabilities != null) {
            for (Capability capability : capabilities) {
                if (capability == null) {
                    continue;
                }
                String kind = capability.kind();
                String id = capability.id();
                if ("pipeline".equals(kind)) {
                    add(claims, "pipeline_id", id);
                } else if ("adapter".equals(kind)) {
                    add(claims, "adapter_id", id);
                } else {
                    add(claims, "feature_id", id);
                }
                add(claims, "feature_id", id);
                add(claims, "implementation_class", capability.implementationClass());
                add(claims, "provider_id", capability.providerId());
            }
        }
        return Set.copyOf(claims);
    }

    private static void addPathClaims(Set<String> claims, Path artifact) {
        if (artifact == null) {
            return;
        }
        try {
            Path normalized = artifact.toAbsolutePath().normalize();
            Path filename = normalized.getFileName();
            if (filename != null) {
                add(claims, "filename", filename.toString());
            }
            String hash = sha256(normalized);
            add(claims, "sha256", hash);
        } catch (Exception ignored) {
            // Path-derived claims are best-effort; metadata claims remain useful.
        }
    }

    private static String sha256(Path path) throws IOException {
        try (var input = Files.newInputStream(path)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[1024 * 1024];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                if (read > 0) {
                    digest.update(buffer, 0, read);
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private static void addAll(Set<String> claims, String kind, Collection<String> values) {
        if (values == null) {
            return;
        }
        for (String value : values) {
            add(claims, kind, value);
        }
    }

    private static void add(Set<String> claims, String kind, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        claims.add(kind + ":" + value.trim());
    }

    public record Capability(
            String kind,
            String id,
            String implementationClass,
            String providerId) {
    }
}
