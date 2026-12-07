package tech.kayys.aqli.cli.commands.features.diagnostics;

import java.util.LinkedHashMap;
import java.util.Map;

/** Location and filesystem facts for one inspected extension root. */
public record FeatureRootReport(
        String path,
        boolean exists,
        boolean directory,
        boolean regularFile) {

    public Map<String, Object> toMap() {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("path", path);
        value.put("exists", exists);
        value.put("directory", directory);
        value.put("regular_file", regularFile);
        return value;
    }
}
