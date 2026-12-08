package tech.kayys.aqli.cli.commands.features.migration;

import java.io.IOException;
import java.nio.file.Path;

/** Executes backup, artifact deletion, then install-lock removal for an eligible artifact. */
public final class FeatureLegacyPruneExecutor {
    private FeatureLegacyPruneExecutor() {}
    public static <B> Result<B> execute(Request request,Operations<B> operations) throws IOException {
        if(request.dryRun()) return new Result<>(true,null);
        B backup=operations.backupCreator().create(request.sourceRoot(),request.sourceJar(),request.backupReason());
        operations.artifactDeleter().delete(request.sourceJar());
        operations.installLockRemover().remove(request.sourceRoot(),request.sourceJar());
        return new Result<>(false,backup);
    }
    public record Request(Path sourceRoot,Path sourceJar,boolean dryRun,String backupReason) {
        public Request {
            if(sourceRoot==null || sourceJar==null) throw new IllegalArgumentException("source paths are required");
            backupReason=backupReason==null || backupReason.isBlank()?"prune-legacy":backupReason;
        }
    }
    public record Result<B>(boolean dryRun,B backup) {}
    public record Operations<B>(BackupCreator<B> backupCreator,ArtifactDeleter artifactDeleter,InstallLockRemover installLockRemover) {
        public Operations {
            if(backupCreator==null || artifactDeleter==null || installLockRemover==null)
                throw new IllegalArgumentException("All prune mutation operations are required");
        }
    }
    @FunctionalInterface public interface BackupCreator<B> { B create(Path root,Path jar,String reason) throws IOException; }
    @FunctionalInterface public interface ArtifactDeleter { void delete(Path jar) throws IOException; }
    @FunctionalInterface public interface InstallLockRemover { void remove(Path root,Path jar) throws IOException; }
}
