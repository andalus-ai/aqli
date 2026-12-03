package tech.kayys.aqli.cli.commands.features.install;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Builds a deterministic, read-only repair plan for one extension directory's install lock.
 *
 * <p>The caller is responsible for discovering roots, inspecting artifacts, enriching package
 * provenance, and persisting the returned entries. This planner only reconciles observed
 * artifact metadata with the existing inventory.</p>
 */
public final class FeatureInstallLockRepairPlanner {
    private FeatureInstallLockRepairPlanner() {
    }

    public static Plan plan(
            Path root,
            Path lockfile,
            Map<String, Map<String, Object>> existingEntries,
            boolean fullDirectory,
            List<JarState> jars,
            String lockError,
            boolean dryRun) {
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(lockfile, "lockfile");

        Map<String, Map<String, Object>> repaired = copyEntries(existingEntries);
        List<Operation> operations = new ArrayList<>();
        List<JarState> orderedJars = jars == null ? List.of()
                : jars.stream().filter(Objects::nonNull)
                        .sorted((left, right) -> left.path().toString().compareTo(right.path().toString()))
                        .toList();
        boolean changed = false;

        if (lockError != null && !lockError.isBlank()) {
            changed = true;
            operations.add(new Operation(lockfile, "lock_recreate",
                    dryRun ? "would_change" : "changed", lockError));
        }

        java.util.Set<String> seenJars = new java.util.LinkedHashSet<>();
        for (JarState jar : orderedJars) {
            Path artifact = jar.path();
            String filename = artifact.getFileName() == null ? artifact.toString()
                    : artifact.getFileName().toString();
            seenJars.add(filename);

            if (jar.error() != null && !jar.error().isBlank()) {
                operations.add(new Operation(artifact, "skip_unreadable", "skipped",
                        "Extension jar is not readable: " + jar.error()));
                continue;
            }

            Map<String, Object> current = jar.currentEntry();
            Map<String, Object> previous = repaired.get(filename);
            if (previous == null || previous.isEmpty()) {
                repaired.put(filename, copyEntry(current));
                changed = true;
                operations.add(new Operation(artifact, "lock_add",
                        dryRun ? "would_change" : "changed",
                        "Extension jar was not tracked in install lock"));
            } else if (!sameInstallLockEntry(previous, current)) {
                repaired.put(filename, copyEntry(jar.refreshedEntry()));
                changed = true;
                boolean tokenizerOnly = sameInstallLockEntryExceptTokenizerMetadata(previous, current);
                operations.add(new Operation(artifact,
                        tokenizerOnly ? "lock_refresh_tokenizer_metadata" : "lock_refresh",
                        dryRun ? "would_change" : "changed",
                        tokenizerOnly
                                ? "Extension jar tokenizer metadata was missing or stale in install lock"
                                : "Extension jar metadata differs from install lock"));
            } else {
                Map<String, Object> enriched = copyEntry(jar.preservedEntry());
                if (!previous.equals(enriched)) {
                    repaired.put(filename, enriched);
                    changed = true;
                    operations.add(new Operation(artifact, "lock_enrich_package",
                            dryRun ? "would_change" : "changed",
                            "Extension install lock source package provenance was enriched"));
                } else {
                    operations.add(new Operation(artifact, "lock_keep", "unchanged",
                            "Extension jar already matches install lock"));
                }
            }
        }

        if (fullDirectory) {
            for (String filename : new ArrayList<>(repaired.keySet())) {
                if (!seenJars.contains(filename)) {
                    repaired.remove(filename);
                    changed = true;
                    operations.add(new Operation(root.resolve(filename).normalize(), "lock_remove_stale",
                            dryRun ? "would_change" : "changed",
                            "Install lock referenced a jar that is no longer present"));
                }
            }
        }

        return new Plan(root, repaired, operations, changed);
    }

    private static boolean sameInstallLockEntry(
            Map<String, Object> previous,
            Map<String, Object> current) {
        if (previous == null || current == null) {
            return false;
        }
        return stringValue(previous.get("sha256")).equalsIgnoreCase(stringValue(current.get("sha256")))
                && longValue(previous.get("size_bytes"), -1L) == longValue(current.get("size_bytes"), -2L)
                && stringValue(previous.get("path")).equals(stringValue(current.get("path")))
                && stringList(previous.get("providers")).equals(stringList(current.get("providers")))
                && stringList(previous.get("adapter_providers")).equals(stringList(current.get("adapter_providers")))
                && stringList(previous.get("model_family_providers")).equals(stringList(current.get("model_family_providers")))
                && stringList(previous.get("aqli_plugin_providers")).equals(stringList(current.get("aqli_plugin_providers")))
                && stringValue(previous.get("plugin_id")).equals(stringValue(current.get("plugin_id")))
                && stringValue(previous.get("plugin_name")).equals(stringValue(current.get("plugin_name")))
                && stringValue(previous.get("plugin_version")).equals(stringValue(current.get("plugin_version")))
                && stringValue(previous.get("plugin_main_class")).equals(stringValue(current.get("plugin_main_class")))
                && stringValue(previous.get("plugin_tokenizer_kind")).equals(stringValue(current.get("plugin_tokenizer_kind")))
                && stringList(previous.get("plugin_tokenizer_kinds")).equals(stringList(current.get("plugin_tokenizer_kinds")))
                && stringValue(previous.get("plugin_tokenizer_metadata_status")).equals(stringValue(current.get("plugin_tokenizer_metadata_status")))
                && stringValue(previous.get("plugin_tokenizer_metadata_pending_reason")).equals(stringValue(current.get("plugin_tokenizer_metadata_pending_reason")))
                && stringValue(previous.get("feature_id")).equals(stringValue(current.get("feature_id")))
                && stringValue(previous.get("feature_name")).equals(stringValue(current.get("feature_name")))
                && stringValue(previous.get("feature_version")).equals(stringValue(current.get("feature_version")))
                && stringList(previous.get("pipelines")).equals(stringList(current.get("pipelines")))
                && stringList(previous.get("model_family_ids")).equals(stringList(current.get("model_family_ids")))
                && stringList(previous.get("model_family_tokenizer_kinds")).equals(stringList(current.get("model_family_tokenizer_kinds")))
                && stringList(previous.get("model_family_tokenizer_metadata_statuses")).equals(stringList(current.get("model_family_tokenizer_metadata_statuses")))
                && objectMap(previous.get("model_family_tokenizer_metadata_pending_reasons")).equals(objectMap(current.get("model_family_tokenizer_metadata_pending_reasons")))
                && stringValue(previous.get("tokenizer_kind")).equals(stringValue(current.get("tokenizer_kind")))
                && stringList(previous.get("tokenizer_kinds")).equals(stringList(current.get("tokenizer_kinds")))
                && stringValue(previous.get("tokenizer_metadata_status")).equals(stringValue(current.get("tokenizer_metadata_status")))
                && stringValue(previous.get("tokenizer_metadata_pending_reason")).equals(stringValue(current.get("tokenizer_metadata_pending_reason")))
                && stringList(previous.get("capabilities")).equals(stringList(current.get("capabilities")))
                && stringList(previous.get("capability_kinds")).equals(stringList(current.get("capability_kinds")));
    }

    private static boolean sameInstallLockEntryExceptTokenizerMetadata(
            Map<String, Object> previous,
            Map<String, Object> current) {
        if (previous == null || current == null) {
            return false;
        }
        return stringValue(previous.get("sha256")).equalsIgnoreCase(stringValue(current.get("sha256")))
                && longValue(previous.get("size_bytes"), -1L) == longValue(current.get("size_bytes"), -2L)
                && stringValue(previous.get("path")).equals(stringValue(current.get("path")))
                && stringList(previous.get("providers")).equals(stringList(current.get("providers")))
                && stringList(previous.get("adapter_providers")).equals(stringList(current.get("adapter_providers")))
                && stringList(previous.get("model_family_providers")).equals(stringList(current.get("model_family_providers")))
                && stringList(previous.get("aqli_plugin_providers")).equals(stringList(current.get("aqli_plugin_providers")))
                && stringValue(previous.get("plugin_id")).equals(stringValue(current.get("plugin_id")))
                && stringValue(previous.get("plugin_name")).equals(stringValue(current.get("plugin_name")))
                && stringValue(previous.get("plugin_version")).equals(stringValue(current.get("plugin_version")))
                && stringValue(previous.get("plugin_main_class")).equals(stringValue(current.get("plugin_main_class")))
                && stringValue(previous.get("feature_id")).equals(stringValue(current.get("feature_id")))
                && stringValue(previous.get("feature_name")).equals(stringValue(current.get("feature_name")))
                && stringValue(previous.get("feature_version")).equals(stringValue(current.get("feature_version")))
                && stringList(previous.get("pipelines")).equals(stringList(current.get("pipelines")))
                && stringList(previous.get("model_family_ids")).equals(stringList(current.get("model_family_ids")))
                && stringList(previous.get("capabilities")).equals(stringList(current.get("capabilities")))
                && stringList(previous.get("capability_kinds")).equals(stringList(current.get("capability_kinds")));
    }

    private static List<String> stringList(Object value) {
        if (value == null) return List.of();
        List<String> values = new ArrayList<>();
        if (value instanceof Iterable<?> iterable) {
            for (Object item : iterable) {
                if (item != null && !String.valueOf(item).isBlank()) values.add(String.valueOf(item).trim());
            }
        } else if (value instanceof String text) {
            for (String item : text.split(",")) if (!item.isBlank()) values.add(item.trim());
        } else if (!String.valueOf(value).isBlank()) {
            values.add(String.valueOf(value).trim());
        }
        return List.copyOf(values);
    }

    private static Map<String, Object> objectMap(Object value) {
        if (!(value instanceof Map<?, ?> raw)) return Map.of();
        Map<String, Object> result = new LinkedHashMap<>();
        raw.forEach((key, item) -> {
            if (key != null) result.put(String.valueOf(key), item);
        });
        return result;
    }

    private static String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private static long longValue(Object value, long fallback) {
        if (value instanceof Number number) return number.longValue();
        if (value != null) {
            try {
                return Long.parseLong(String.valueOf(value).trim());
            } catch (NumberFormatException ignored) {
                return fallback;
            }
        }
        return fallback;
    }

    private static Map<String, Map<String, Object>> copyEntries(Map<String, Map<String, Object>> entries) {
        Map<String, Map<String, Object>> copy = new LinkedHashMap<>();
        if (entries != null) entries.forEach((key, value) -> copy.put(key, copyEntry(value)));
        return copy;
    }

    private static Map<String, Object> copyEntry(Map<String, Object> entry) {
        Map<String, Object> copy = new LinkedHashMap<>();
        if (entry != null) entry.forEach((key, value) -> copy.put(key, copyValue(value)));
        return copy;
    }

    private static Object copyValue(Object value) {
        if (value instanceof Map<?, ?> raw) {
            Map<String, Object> copy = new LinkedHashMap<>();
            raw.forEach((key, item) -> {
                if (key != null) copy.put(String.valueOf(key), copyValue(item));
            });
            return copy;
        }
        if (value instanceof List<?> list) {
            return list.stream().map(FeatureInstallLockRepairPlanner::copyValue)
                    .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        }
        return value;
    }

    private static Map<String, Object> immutableEntry(Map<String, Object> entry) {
        Map<String, Object> immutable = new LinkedHashMap<>();
        if (entry != null) entry.forEach((key, value) -> immutable.put(key, immutableValue(value)));
        return java.util.Collections.unmodifiableMap(immutable);
    }

    private static Object immutableValue(Object value) {
        if (value instanceof Map<?, ?> raw) {
            Map<String, Object> immutable = new LinkedHashMap<>();
            raw.forEach((key, item) -> {
                if (key != null) immutable.put(String.valueOf(key), immutableValue(item));
            });
            return java.util.Collections.unmodifiableMap(immutable);
        }
        if (value instanceof List<?> list) {
            return list.stream().map(FeatureInstallLockRepairPlanner::immutableValue).toList();
        }
        return value;
    }

    public record JarState(
            Path path,
            Map<String, Object> currentEntry,
            Map<String, Object> refreshedEntry,
            Map<String, Object> preservedEntry,
            String error) {
        public JarState {
            Objects.requireNonNull(path, "path");
            currentEntry = immutableEntry(currentEntry);
            refreshedEntry = immutableEntry(refreshedEntry == null ? currentEntry : refreshedEntry);
            preservedEntry = immutableEntry(preservedEntry == null ? currentEntry : preservedEntry);
            error = error == null ? "" : error;
        }

        public static JarState unreadable(Path path, String error) {
            return new JarState(path, Map.of(), Map.of(), Map.of(), error);
        }
    }

    private static Map<String, Object> immutableEntry(Map<String, Object> entry) {
        return java.util.Collections.unmodifiableMap(new LinkedHashMap<>(entry == null ? Map.of() : entry));
    }

    public record Operation(Path path, String action, String status, String message) {
    }

    public record Plan(
            Path root,
            Map<String, Map<String, Object>> entries,
            List<Operation> operations,
            boolean changed) {
        public Plan {
            Map<String, Map<String, Object>> immutable = new LinkedHashMap<>();
            if (entries != null) entries.forEach((key, value) -> immutable.put(key, immutableEntry(value)));
            entries = java.util.Collections.unmodifiableMap(immutable);
            operations = operations == null ? List.of() : List.copyOf(operations);
        }
    }
}
