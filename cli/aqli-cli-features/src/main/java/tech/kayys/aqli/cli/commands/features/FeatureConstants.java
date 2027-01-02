package tech.kayys.aqli.cli.commands.features;

/**
 * Shared constants for extension/feature discovery, manifests, lockfiles, and backups.
 */
public final class FeatureConstants {

    public static final String SERVICE_ENTRY = "META-INF/services/tech.kayys.aqli.spi.pipeline.ModelPipeline";
    public static final String ADAPTER_SERVICE_ENTRY = "META-INF/services/tech.kayys.aqli.spi.feature.FeatureAdapter";
    public static final String MODEL_FAMILY_KIND = "model-family";
    public static final String MODEL_FAMILY_SERVICE_ENTRY =
            "META-INF/services/tech.kayys.aljabr.spi.model.ModelFamilyPlugin";
    public static final String AQLI_PLUGIN_SERVICE_ENTRY =
            "META-INF/services/tech.kayys.aqli.spi.plugin.AqliPlugin";
    public static final String MANIFEST_ENTRY = "META-INF/aqli-extension.json";
    public static final String LEGACY_MANIFEST_ENTRY = "META-INF/aqli-feature.json";
    public static final String PLUGIN_DESCRIPTOR_ENTRY = "plugin.json";
    public static final String PACKAGE_MANIFEST_ENTRY = "aqli-package.json";
    public static final String EXTENSION_PATH_PROPERTY = "aqli.extensions.path";
    public static final String EXTENSION_PATH_ENV = "AQLI_EXTENSION_PATH";
    public static final String LEGACY_FEATURE_PATH_PROPERTY = "aqli.features.path";
    public static final String LEGACY_FEATURE_PATH_ENV = "AQLI_FEATURE_PATH";
    public static final String DEFAULT_RUNTIME_VERSION = "dev";
    public static final String INSTALL_LOCKFILE = "aqli-extensions.lock.json";
    public static final String LEGACY_INSTALL_LOCKFILE = "aqli-features.lock.json";
    public static final String FEATURE_BACKUP_DIR = ".aqli-extension-backups";
    public static final String LEGACY_FEATURE_BACKUP_DIR = ".aqli-feature-backups";

    private FeatureConstants() {
    }
}
