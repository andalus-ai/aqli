package tech.kayys.aqli.cli.commands.features.diagnostics;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable result of repairing extension install-lock inventories.
 *
 * <p>The report owns its stable JSON representation, summary counts, and
 * terminal-printer projection so command classes do not need to model repair
 * diagnostics themselves.</p>
 */
public record FeatureRepairReport(boolean dryRun, List<Operation> operations) {

    public FeatureRepairReport {
        operations = operations == null ? List.of() : List.copyOf(operations);
    }

    public Summary summary() {
        int changed = 0;
        int unchanged = 0;
        int skipped = 0;
        int error = 0;
        for (Operation operation : operations) {
            String status = operation.status();
            if ("changed".equals(status) || "would_change".equals(status)) {
                changed++;
            } else if ("unchanged".equals(status)) {
                unchanged++;
            } else if ("skipped".equals(status)) {
                skipped++;
            } else if ("error".equals(status)) {
                error++;
            }
        }
        return new Summary(operations.size(), changed, unchanged, skipped, error);
    }

    public boolean hasErrors() {
        return summary().error() > 0;
    }

    public FeatureDoctorTerminalPrinter.RepairReport terminalReport() {
        return new FeatureDoctorTerminalPrinter.RepairReport(dryRun, operations.stream()
                .map(operation -> new FeatureDoctorTerminalPrinter.RepairOperation(
                        operation.path(), operation.action(), operation.status(), operation.message()))
                .toList());
    }

    public Map<String, Object> toMap() {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("dry_run", dryRun);
        value.put("summary", summary().toMap());
        value.put("operations", operations.stream().map(Operation::toMap).toList());
        return value;
    }

    public record Summary(int operations, int changed, int unchanged, int skipped, int error) {
        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("operations", operations);
            value.put("changed", changed);
            value.put("unchanged", unchanged);
            value.put("skipped", skipped);
            value.put("error", error);
            return value;
        }
    }

    public record Operation(String root, String path, String action, String status, String message) {
        public static Operation error(Path root, Path path, String action, String message) {
            return new Operation(root.toString(), path.toString(), action, "error", message);
        }

        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("root", root);
            value.put("path", path);
            value.put("action", action);
            value.put("status", status);
            if (message != null && !message.isBlank()) {
                value.put("message", message);
            }
            return value;
        }
    }
}
