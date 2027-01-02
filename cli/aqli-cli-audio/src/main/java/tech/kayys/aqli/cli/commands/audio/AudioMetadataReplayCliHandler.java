package tech.kayys.aqli.cli.commands.audio;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/** Applies audio replay metadata as defaults to the current CLI run options. */
public final class AudioMetadataReplayCliHandler {

    private AudioMetadataReplayCliHandler() {
    }

    public static Result load(String replayPath, RunInputs current) {
        Objects.requireNonNull(current, "current");
        if (isBlank(replayPath)) {
            return new Result(true, null, null, current);
        }

        try {
            Path sidecarPath = Path.of(replayPath);
            if (!Files.isRegularFile(sidecarPath)) {
                return new Result(
                        false,
                        "Error: audio metadata replay file not found: " + replayPath,
                        null,
                        current);
            }
            AudioMetadataReplayParser.Plan plan = new AudioMetadataReplayParser().parse(sidecarPath);
            if (plan == null) {
                return new Result(
                        false,
                        "Error: invalid audio metadata replay file: " + replayPath,
                        null,
                        current);
            }

            RunInputs replayed = applyPlan(current, plan);
            if (isBlank(current.outputPath()) && isBlank(replayed.outputPath())) {
                replayed = withOutputPath(
                        replayed,
                        AudioReplayOutputPathResolver.resolve(plan.outputPath(), replayed.audioOptions().format())
                                .toString());
            }
            return new Result(
                    true,
                    null,
                    sidecarPath.toAbsolutePath().normalize().toString(),
                    replayed);
        } catch (Exception e) {
            return new Result(
                    false,
                    "Error: failed to load audio metadata replay file: " + e.getMessage(),
                    null,
                    current);
        }
    }

    private static RunInputs applyPlan(RunInputs current, AudioMetadataReplayParser.Plan plan) {
        String modelId = current.modelId();
        String modelDir = current.modelDir();
        String modelFile = current.modelFile();
        String modelPath = current.modelPath();
        String providerId = current.providerId();
        String runner = current.runner();
        String prompt = current.prompt();
        AudioRunOptions audioOptions = current.audioOptions().withReplayPlan(plan);

        for (AudioMetadataReplayParser.ReplayOption option : plan.options()) {
            Object value = option.value();
            switch (option.option()) {
                case MODEL -> {
                    if (!isBlank((String) value)
                            && isBlank(modelId)
                            && isBlank(modelDir)
                            && isBlank(modelFile)
                            && isBlank(modelPath)) {
                        ModelTarget target = resolveModelTarget((String) value);
                        modelId = target.modelId();
                        modelDir = target.modelDir();
                        modelFile = target.modelFile();
                    }
                }
                case MODEL_DIR -> {
                    if (isBlank(modelDir)) {
                        modelDir = (String) value;
                    }
                }
                case MODEL_FILE -> {
                    if (isBlank(modelFile)) {
                        modelFile = (String) value;
                    }
                }
                case MODEL_PATH -> {
                    if (isBlank(modelPath)) {
                        modelPath = (String) value;
                    }
                }
                case PROVIDER -> {
                    if (isBlank(providerId)) {
                        providerId = (String) value;
                    }
                }
                case RUNNER -> {
                    if (isBlank(runner)) {
                        runner = (String) value;
                    }
                }
                case PROMPT -> {
                    if (isBlank(prompt)) {
                        prompt = (String) value;
                    }
                }
                default -> {
                }
            }
        }

        return new RunInputs(
                modelId,
                modelDir,
                modelFile,
                modelPath,
                providerId,
                runner,
                prompt,
                current.outputPath(),
                audioOptions);
    }

    private static ModelTarget resolveModelTarget(String value) {
        if (isBlank(value)) {
            return new ModelTarget(null, null, null);
        }
        try {
            Path path = Path.of(value);
            if (Files.isDirectory(path)) {
                return new ModelTarget(null, value, null);
            }
            if (Files.isRegularFile(path)) {
                return new ModelTarget(null, null, value);
            }
        } catch (Exception ignored) {
        }
        return new ModelTarget(value, null, null);
    }

    private static RunInputs withOutputPath(RunInputs current, String outputPath) {
        return new RunInputs(
                current.modelId(),
                current.modelDir(),
                current.modelFile(),
                current.modelPath(),
                current.providerId(),
                current.runner(),
                current.prompt(),
                outputPath,
                current.audioOptions());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public record RunInputs(
            String modelId,
            String modelDir,
            String modelFile,
            String modelPath,
            String providerId,
            String runner,
            String prompt,
            String outputPath,
            AudioRunOptions audioOptions) {
        public RunInputs {
            Objects.requireNonNull(audioOptions, "audioOptions");
        }
    }

    public record Result(boolean successful, String error, String sidecarPath, RunInputs inputs) {
        public Result {
            Objects.requireNonNull(inputs, "inputs");
        }
    }

    private record ModelTarget(String modelId, String modelDir, String modelFile) {
    }
}
