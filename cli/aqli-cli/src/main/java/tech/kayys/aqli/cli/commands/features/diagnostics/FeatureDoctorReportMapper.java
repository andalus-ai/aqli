package tech.kayys.aqli.cli.commands.features.diagnostics;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the stable JSON-shaped representation of an extension doctor report.
 *
 * <p>Diagnostic policy and validation remain with the report and validation
 * collaborators; this mapper only composes their already-computed values.
 */
public final class FeatureDoctorReportMapper {

    private FeatureDoctorReportMapper() {
    }

    public static Map<String, Object> toMap(
            Map<String, Object> runtime,
            List<Map<String, Object>> roots,
            Map<String, Object> summary,
            Map<String, Object> collisions,
            List<Map<String, Object>> jars) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("runtime", runtime);
        value.put("roots", roots);
        value.put("summary", summary);
        value.put("collisions", collisions);
        value.put("jars", jars);
        return value;
    }
}
