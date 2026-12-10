package tech.kayys.aqli.cli.commands;

import java.util.Optional;

import tech.kayys.aqli.sdk.model.HuggingFacePullRequest;
import tech.kayys.aqli.sdk.model.PullProgress;
import tech.kayys.aqli.sdk.runtime.AqliRuntime;

final class HuggingFaceRunModelFallback {

    record Options(
            String providerId,
            boolean mcpProvider,
            boolean offline,
            boolean force,
            String branch,
            boolean quietOutput,
            boolean structuredOutput) {
    }

    private HuggingFaceRunModelFallback() {
    }

    static LocalModelIndex.Entry resolve(
            String requestedModel,
            String preferredFormat,
            Options options,
            AqliRuntime sdk) throws Exception {
        String repoId = ModelSourceResolver.huggingFaceRepositoryId(requestedModel);
        if (repoId == null || ModelSourceRoutingPolicy.isRemoteProvider(options.providerId())
                || options.mcpProvider()) {
            return null;
        }

        Optional<LocalModelIndex.Entry> existing = findLocalIndexEntry(repoId, preferredFormat);
        if (existing.isPresent() && !options.force()) {
            return existing.get();
        }

        if (options.offline()) {
            System.err.println("Error: Model " + repoId
                    + " is not installed locally, and --offline/--local disables automatic downloads.");
            System.err.println("Run once online: aqli pull " + repoId);
            return null;
        }

        String branch = options.branch();
        String revision = branch == null || branch.isBlank() ? "main" : branch.trim();
        if (!options.structuredOutput()) {
            System.out.println("Model not found locally; pulling hf:" + repoId
                    + ("main".equalsIgnoreCase(revision) ? "" : "@" + revision) + "...");
        }
        sdk.pullHuggingFaceModel(
                HuggingFacePullRequest.builder()
                        .modelSpec("hf:" + repoId)
                        .revision(revision)
                        .format(preferredFormat)
                        .force(options.force())
                        .build(),
                progress -> printProgress(repoId, progress, options.quietOutput()));
        if (!options.quietOutput()) {
            System.out.println();
        }
        LocalModelIndex.refreshFromDisk();

        Optional<LocalModelIndex.Entry> downloaded = findLocalIndexEntry(repoId, preferredFormat);
        if (downloaded.isPresent()) {
            return downloaded.get();
        }
        throw new IllegalStateException("download finished, but no local"
                + (preferredFormat == null ? "" : " " + preferredFormat)
                + " artifact was indexed for " + repoId);
    }

    private static Optional<LocalModelIndex.Entry> findLocalIndexEntry(String repoId, String preferredFormat) {
        return LocalModelIndexResolver.find(
                repoId,
                preferredFormat,
                (ref, format) -> format == null
                        ? LocalModelIndex.find(ref)
                        : LocalModelIndex.find(ref, format));
    }

    private static void printProgress(String repoId, PullProgress progress, boolean quietOutput) {
        if (quietOutput) {
            return;
        }
        if (progress.getTotal() > 0) {
            System.out.printf("\r  Downloading %s: %3d%% (%d/%d MB)",
                    repoId,
                    progress.getPercentComplete(),
                    progress.getCompleted() / 1024 / 1024,
                    progress.getTotal() / 1024 / 1024);
        } else {
            System.out.printf("\r  %s", progress.getStatus());
        }
        System.out.flush();
    }
}
