package tech.kayys.aqli.cli.commands.features.diagnostics;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Immutable runtime facts used by extension compatibility and doctor reporting. */
public record FeatureRuntimeContext(
        String aqliVersion,
        String javaVersion,
        boolean nativeImage,
        boolean dynamicExtensionLoading,
        List<String> ignoredLegacyExtensionPaths) {

    public FeatureRuntimeContext {
        ignoredLegacyExtensionPaths = ignoredLegacyExtensionPaths == null
                ? List.of()
                : List.copyOf(ignoredLegacyExtensionPaths);
    }

    public Map<String, Object> toMap() {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("aqli_version", aqliVersion);
        value.put("java_version", javaVersion);
        value.put("native_image", nativeImage);
        value.put("dynamic_extension_loading", dynamicExtensionLoading);
        value.put("extension_loading_mode", dynamicExtensionLoading ? "jvm-dynamic" : "aot-only");
        value.put("ignored_legacy_extension_paths", ignoredLegacyExtensionPaths);
        return value;
    }
}
