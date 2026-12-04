package tech.kayys.aqli.cli.commands.features.diagnostics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class FeatureDoctorReportMapperTest {

    @Test
    void mapsDoctorSectionsInStableOrderWithoutRecomputingDiagnostics() {
        Map<String, Object> runtime = Map.of("aqli_version", "1.0");
        Map<String, Object> root = new FeatureRootReport("/extensions", true, true, false).toMap();
        Map<String, Object> summary = Map.of("jars", 1);
        Map<String, Object> collisions = Map.of("count", 0);
        Map<String, Object> jar = Map.of("path", "/extensions/example.jar");

        Map<String, Object> report = FeatureDoctorReportMapper.toMap(
                runtime, List.of(root), summary, collisions, List.of(jar));

        assertIterableEquals(
                List.of("runtime", "roots", "summary", "collisions", "jars"),
                report.keySet());
        assertEquals(runtime, report.get("runtime"));
        assertEquals(List.of(root), report.get("roots"));
        assertEquals(summary, report.get("summary"));
        assertEquals(collisions, report.get("collisions"));
        assertEquals(List.of(jar), report.get("jars"));
    }

    @Test
    void rootReportUsesStableJsonFieldNames() {
        FeatureRootReport root = new FeatureRootReport("/extensions", true, true, false);

        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("path", "/extensions");
        expected.put("exists", true);
        expected.put("directory", true);
        expected.put("regular_file", false);

        assertEquals(expected, root.toMap());
    }
}
