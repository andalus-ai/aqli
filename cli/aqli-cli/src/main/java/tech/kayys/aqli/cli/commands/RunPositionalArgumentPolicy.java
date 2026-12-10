package tech.kayys.aqli.cli.commands;

import java.io.PrintStream;
import java.util.List;
import java.util.Objects;

import tech.kayys.aqli.cli.commands.audio.AudioRunOptions;

/** Repairs supported legacy positional output syntax and rejects unknown positional arguments. */
final class RunPositionalArgumentPolicy {

    record Result(
            boolean accepted,
            String outputPath,
            AudioRunOptions audioOptions,
            List<String> positionalArgs) {
        Result {
            positionalArgs = positionalArgs == null ? List.of() : List.copyOf(positionalArgs);
        }
    }

    private RunPositionalArgumentPolicy() {
    }

    static Result repair(
            List<String> positionalArgs,
            String outputPath,
            AudioRunOptions audioOptions,
            PrintStream error) {
        Objects.requireNonNull(error, "error");
        List<String> args = positionalArgs == null ? List.of() : List.copyOf(positionalArgs);
        if (args.isEmpty()) {
            return new Result(true, outputPath, audioOptions, List.of());
        }

        String voice = audioOptions == null ? null : audioOptions.voice();
        if (args.size() == 1
                && outputPath == null
                && voice != null
                && voice.contains("--output")) {
            String repairedVoice = voice.substring(0, voice.indexOf("--output")).trim();
            if (!repairedVoice.isBlank()) {
                String repairedOutputPath = args.get(0);
                AudioRunOptions repairedAudioOptions = audioOptions.withVoice(repairedVoice);
                error.println("Warning: detected a missing space before --output; interpreting as "
                        + "--voice \"" + repairedVoice + "\" --output " + repairedOutputPath);
                return new Result(true, repairedOutputPath, repairedAudioOptions, List.of());
            }
        }

        error.println("Error: unexpected positional argument"
                + (args.size() == 1 ? "" : "s")
                + ": " + String.join(" ", args));
        if (voice != null && voice.contains("--output")) {
            error.println("Hint: add a space before --output, for example:");
            error.println("  --voice \"" + voice.substring(0, voice.indexOf("--output")).trim()
                    + "\" --output " + args.get(0));
        }
        return new Result(false, outputPath, audioOptions, args);
    }
}
