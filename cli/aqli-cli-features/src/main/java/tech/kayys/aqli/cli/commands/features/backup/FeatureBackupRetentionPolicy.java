package tech.kayys.aqli.cli.commands.features.backup;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Pure per-artifact retention planning; performs no filesystem operations. */
public final class FeatureBackupRetentionPolicy {
    private static final Comparator<Backup> NEWEST_FIRST =
            Comparator.comparing(Backup::createdAt, Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(Backup::path, Comparator.nullsLast(Comparator.reverseOrder()));

    private FeatureBackupRetentionPolicy() {}

    /**
     * Plans retention independently for each installed artifact filename.
     * The input's filename grouping order is preserved; each group is ordered newest first.
     */
    public static List<Decision> plan(List<Backup> backups, int keep) {
        Objects.requireNonNull(backups, "backups");
        if (keep < 0) {
            throw new IllegalArgumentException("keep must be >= 0");
        }
        Map<String, List<Backup>> byFilename = new LinkedHashMap<>();
        for (Backup backup : backups) {
            Objects.requireNonNull(backup, "backup");
            byFilename.computeIfAbsent(backup.filename(), ignored -> new ArrayList<>()).add(backup);
        }

        List<Decision> decisions = new ArrayList<>();
        for (List<Backup> group : byFilename.values()) {
            group.sort(NEWEST_FIRST);
            for (int index = 0; index < group.size(); index++) {
                decisions.add(new Decision(group.get(index), index < keep));
            }
        }
        return List.copyOf(decisions);
    }

    public record Backup(String path, String metadataPath, String filename, String createdAt) {
        public Backup {
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(metadataPath, "metadataPath");
            Objects.requireNonNull(filename, "filename");
        }
    }

    public record Decision(Backup backup, boolean keep) {
        public Decision {
            Objects.requireNonNull(backup, "backup");
        }
    }
}
