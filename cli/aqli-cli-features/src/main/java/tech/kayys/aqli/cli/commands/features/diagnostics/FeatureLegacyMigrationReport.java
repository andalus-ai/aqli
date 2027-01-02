package tech.kayys.aqli.cli.commands.features.diagnostics;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable diagnostic snapshot of legacy extension migration state.
 *
 * <p>Filesystem inspection, archive matching, and mutation remain outside this
 * model. It owns only status aggregation and stable JSON/terminal projections.</p>
 */
public record FeatureLegacyMigrationReport(
        String sourceRoot,
        String targetRoot,
        String target,
        boolean dryRun,
        String lockfile,
        List<Operation> operations) {

    public FeatureLegacyMigrationReport {
        operations = operations == null ? List.of() : List.copyOf(operations);
    }

    public Summary summary() {
        int archived = 0;
        int wouldArchive = 0;
        int skipped = 0;
        int error = 0;
        for (Operation operation : operations) {
            String status = operation.status();
            if ("archived".equals(status)) archived++;
            else if ("would_archive".equals(status)) wouldArchive++;
            else if ("skipped".equals(status)) skipped++;
            else if ("error".equals(status)) error++;
        }
        return new Summary(operations.size(), archived, wouldArchive, skipped, error);
    }

    public boolean hasErrors() {
        return summary().error() > 0;
    }

    public boolean shouldPrintMigrationStatus() {
        Summary value = summary();
        return value.wouldArchive() > 0 || value.error() > 0 || unpairedLegacyJarCount() > 0;
    }

    public int unpairedLegacyJarCount() {
        int count = 0;
        for (Operation operation : operations) {
            if ("skipped".equals(operation.status())
                    && "no_preferred_match".equals(operation.action())
                    && operation.hasLegacyJar()) {
                count++;
            }
        }
        return count;
    }

    private String migrationStatus() {
        Summary value = summary();
        if (value.error() > 0) return "needs_attention";
        if (value.wouldArchive() > 0) return "cleanup_available";
        if (unpairedLegacyJarCount() > 0) return "migration_available";
        return "clean";
    }

    private String migrationNextStep() {
        Summary value = summary();
        if (value.error() > 0) {
            return "Inspect the legacy migration issue, then rerun aqli extensions migrate --dry-run.";
        }
        if (value.wouldArchive() > 0) return "aqli extensions finalize-migration --dry-run";
        if (unpairedLegacyJarCount() > 0) return "aqli extensions migrate --dry-run";
        return "";
    }

    public Map<String, Object> toStatusMap() {
        Summary value = summary();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("source_root", sourceRoot);
        result.put("target_root", targetRoot);
        result.put("runtime_scanned", false);
        result.put("status", migrationStatus());
        result.put("summary", value.toMap());
        result.put("unpaired_legacy_jars", unpairedLegacyJarCount());
        result.put("next_step", migrationNextStep());
        result.put("operations", operations.stream()
                .filter(Operation::hasLegacyJar)
                .map(Operation::toStatusMap)
                .toList());
        return result;
    }

    public Map<String, Object> toMap() {
        return toMap("prune-legacy");
    }

    public Map<String, Object> toMap(String action) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("action", action == null || action.isBlank() ? "prune-legacy" : action);
        result.put("source_root", sourceRoot);
        result.put("target_root", targetRoot);
        result.put("target", target == null ? "" : target);
        result.put("dry_run", dryRun);
        result.put("lockfile", lockfile);
        result.put("summary", summary().toMap());
        result.put("operations", operations.stream().map(Operation::toMap).toList());
        return result;
    }

    public FeatureDoctorTerminalPrinter.LegacyMigrationReport terminalReport() {
        Summary value = summary();
        return new FeatureDoctorTerminalPrinter.LegacyMigrationReport(
                sourceRoot, targetRoot, value.wouldArchive(), unpairedLegacyJarCount(),
                value.error(), shouldPrintMigrationStatus());
    }

    public record Summary(int operations, int archived, int wouldArchive, int skipped, int error) {
        public Map<String, Object> toMap() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("operations", operations);
            result.put("archived", archived);
            result.put("would_archive", wouldArchive);
            result.put("skipped", skipped);
            result.put("error", error);
            return result;
        }
    }

    public record Operation(
            String source,
            String matched,
            String action,
            String status,
            String message,
            boolean backupCreated,
            boolean wouldBackup,
            Map<String, Object> backup,
            Map<String, Object> jar,
            Map<String, Object> matchedJar,
            List<String> matchReasons) {

        public Operation {
            backup = immutableMap(backup);
            jar = immutableMap(jar);
            matchedJar = immutableMap(matchedJar);
            matchReasons = matchReasons == null ? List.of() : List.copyOf(matchReasons);
        }

        private static Map<String, Object> immutableMap(Map<String, Object> value) {
            return value == null ? null : Collections.unmodifiableMap(new LinkedHashMap<>(value));
        }

        public boolean hasLegacyJar() {
            return jar != null || "would_archive".equals(status) || "archived".equals(status)
                    || "no_preferred_match".equals(action) || "unreadable".equals(action);
        }

        public Map<String, Object> toMap() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("source", source);
            result.put("matched", matched);
            result.put("action", action);
            result.put("status", status);
            if (message != null && !message.isBlank()) result.put("message", message);
            result.put("backup_created", backupCreated);
            result.put("would_backup", wouldBackup);
            if (backup != null) result.put("backup", backup);
            if (jar != null) result.put("jar", jar);
            if (matchedJar != null) result.put("matched_jar", matchedJar);
            if (!matchReasons.isEmpty()) result.put("match_reasons", matchReasons);
            return result;
        }

        public Map<String, Object> toStatusMap() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("source", source);
            result.put("matched", matched);
            result.put("action", action);
            result.put("status", status);
            if (message != null && !message.isBlank()) result.put("message", message);
            if (!matchReasons.isEmpty()) result.put("match_reasons", matchReasons);
            return result;
        }
    }
}
