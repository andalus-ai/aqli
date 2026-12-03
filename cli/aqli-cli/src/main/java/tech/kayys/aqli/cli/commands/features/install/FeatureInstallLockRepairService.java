package tech.kayys.aqli.cli.commands.features.install;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Coordinates discovery, inspection, planning, and persistence for install-lock repair.
 *
 * <p>Artifact inspection and provenance enrichment are supplied by the owning feature
 * command because they depend on extension manifest semantics. Repair policy remains in
 * {@link FeatureInstallLockRepairPlanner}, while lockfile persistence remains in
 * {@link FeatureInstallLockStore}.</p>
 */
public final class FeatureInstallLockRepairService {
    private FeatureInstallLockRepairService() {
    }

    public static Report repair(
            List<Path> roots,
            boolean dryRun,
            Function<Path, JarInspection> inspector,
            BiFunction<Map<String, Object>, Map<String, Object>, Map<String, Object>> provenanceEnricher,
            Map<String, Object> runtimeMetadata) {
        if (inspector == null) {
            throw new IllegalArgumentException("Jar inspector is required");
        }
        Map<Path, RootPlan> plans = new LinkedHashMap<>();
        List<Operation> operations = new ArrayList<>();

        for (Path root : roots == null ? List.<Path>of() : roots) {
            if (root == null) {
                continue;
            }
            Path normalizedRoot = normalize(root);
            if (Files.isRegularFile(normalizedRoot) && isJar(normalizedRoot)) {
                Path parent = normalizedRoot.getParent();
                Path installRoot = parent == null ? normalize(Path.of(".")) : parent;
                plans.computeIfAbsent(installRoot, RootPlan::new).jars.add(normalizedRoot);
            } else if (Files.isDirectory(normalizedRoot)) {
                RootPlan plan = plans.computeIfAbsent(normalizedRoot, RootPlan::new);
                plan.fullDirectory = true;
                try (var stream = Files.list(normalizedRoot)) {
                    stream.filter(path -> Files.isRegularFile(path) && isJar(path))
                            .map(FeatureInstallLockRepairService::normalize)
                            .sorted()
                            .forEach(plan.jars::add);
                } catch (Exception e) {
                    operations.add(new Operation(normalizedRoot, normalizedRoot,
                            "scan_failed", "error", "Failed to scan extension directory: " + e.getMessage()));
                }
            } else {
                operations.add(new Operation(normalizedRoot, normalizedRoot,
                        "skip_root", "skipped", "Extension root is not a readable jar or directory"));
            }
        }

        for (RootPlan plan : plans.values()) {
            operations.addAll(repairRoot(plan, dryRun, inspector, provenanceEnricher, runtimeMetadata));
        }
        return new Report(dryRun, operations);
    }

    private static List<Operation> repairRoot(
            RootPlan rootPlan,
            boolean dryRun,
            Function<Path, JarInspection> inspector,
            BiFunction<Map<String, Object>, Map<String, Object>, Map<String, Object>> provenanceEnricher,
            Map<String, Object> runtimeMetadata) {
        FeatureInstallLockStore.State state = FeatureInstallLockStore.read(rootPlan.root);
        List<FeatureInstallLockRepairPlanner.JarState> jarStates = new ArrayList<>();
        for (Path jar : rootPlan.jars.stream().sorted().toList()) {
            JarInspection inspection;
            try {
                inspection = inspector.apply(jar);
            } catch (RuntimeException e) {
                inspection = JarInspection.unreadable(e.getMessage());
            }
            if (inspection == null || !inspection.readable()) {
                jarStates.add(FeatureInstallLockRepairPlanner.JarState.unreadable(
                        jar, inspection == null ? "Jar inspector returned no result" : inspection.error()));
                continue;
            }

            String filename = jar.getFileName() == null ? jar.toString() : jar.getFileName().toString();
            Map<String, Object> current = inspection.entry();
            Map<String, Object> previous = state.entries().get(filename);
            Map<String, Object> refreshed = enrich(provenanceEnricher, previous, current);
            Map<String, Object> preserved = enrich(provenanceEnricher, previous, previous);
            jarStates.add(new FeatureInstallLockRepairPlanner.JarState(
                    jar, current, refreshed, preserved, ""));
        }

        FeatureInstallLockRepairPlanner.Plan plan = FeatureInstallLockRepairPlanner.plan(
                rootPlan.root,
                FeatureInstallLockStore.path(rootPlan.root),
                state.entries(),
                rootPlan.fullDirectory,
                jarStates,
                state.error(),
                dryRun);
        List<Operation> operations = new ArrayList<>();
        for (FeatureInstallLockRepairPlanner.Operation operation : plan.operations()) {
            operations.add(new Operation(rootPlan.root, operation.path(),
                    operation.action(), operation.status(), operation.message()));
        }
        if (plan.changed() && !dryRun) {
            try {
                FeatureInstallLockStore.write(rootPlan.root, plan.entries(), runtimeMetadata);
            } catch (IOException e) {
                operations.add(new Operation(rootPlan.root, FeatureInstallLockStore.path(rootPlan.root),
                        "write_failed", "error", "Failed to write install lock: " + e.getMessage()));
            }
        }
        return operations;
    }

    private static Map<String, Object> enrich(
            BiFunction<Map<String, Object>, Map<String, Object>, Map<String, Object>> enricher,
            Map<String, Object> previous,
            Map<String, Object> candidate) {
        if (enricher == null) {
            return candidate == null ? Map.of() : candidate;
        }
        Map<String, Object> enriched = enricher.apply(previous, candidate);
        return enriched == null ? (candidate == null ? Map.of() : candidate) : enriched;
    }

    private static Path normalize(Path path) {
        return path.toAbsolutePath().normalize();
    }

    private static boolean isJar(Path path) {
        Path filename = path.getFileName();
        return filename != null && filename.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar");
    }

    private static final class RootPlan {
        private final Path root;
        private final Set<Path> jars = new LinkedHashSet<>();
        private boolean fullDirectory;

        private RootPlan(Path root) {
            this.root = root;
        }
    }

    public record JarInspection(boolean readable, Map<String, Object> entry, String error) {
        public JarInspection {
            entry = entry == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(entry));
            error = error == null ? "" : error;
        }

        public static JarInspection readable(Map<String, Object> entry) {
            return new JarInspection(true, entry, "");
        }

        public static JarInspection unreadable(String error) {
            return new JarInspection(false, Map.of(), error);
        }
    }

    public record Operation(Path root, Path path, String action, String status, String message) {
    }

    public record Report(boolean dryRun, List<Operation> operations) {
        public Report {
            operations = operations == null ? List.of() : List.copyOf(operations);
        }

        public boolean hasErrors() {
            return operations.stream().anyMatch(operation -> "error".equals(operation.status()));
        }
    }
}
