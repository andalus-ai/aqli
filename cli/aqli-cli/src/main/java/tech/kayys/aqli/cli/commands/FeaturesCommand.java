package tech.kayys.aqli.cli.commands;
import tech.kayys.aqli.sdk.route.*;
import tech.kayys.aqli.safetensor.engine.route.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.arc.Unremovable;
import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import tech.kayys.aqli.cli.commands.features.FeatureBackupService;
import tech.kayys.aqli.cli.commands.features.FeatureConstants;
import tech.kayys.aqli.cli.commands.features.FeatureExtensionIndexService;
import tech.kayys.aqli.cli.commands.features.FeatureInspectionService;
import tech.kayys.aqli.cli.commands.features.FeatureInstallLockService;
import tech.kayys.aqli.cli.commands.features.FeatureManifestSupport;
import tech.kayys.aqli.cli.commands.features.FeatureMigrationService;
import tech.kayys.aqli.cli.commands.features.FeatureModels;
import tech.kayys.aqli.cli.commands.features.FeaturePrinter;
import tech.kayys.aqli.cli.commands.features.FeatureScaffoldService;
import tech.kayys.aqli.cli.commands.features.FeatureSupport;
import tech.kayys.aqli.cli.commands.features.FeatureValidationService;
import tech.kayys.aqli.cli.util.ExternalPluginClasspath;

import static tech.kayys.aqli.cli.commands.features.FeatureModels.*;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.CodeSource;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarFile;
import java.util.regex.Pattern;
import java.util.concurrent.Callable;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

@Dependent
@Unremovable
@Command(
        name = "extensions",
        aliases = { "features", "feature", "pipelines" },
        mixinStandardHelpOptions = true,
        description = "List and manage installable Aqli extensions and their exposed features",
        subcommands = {
                FeaturesCommand.Init.class,
                FeaturesCommand.Kinds.class,
                FeaturesCommand.Index.class,
                FeaturesCommand.Doctor.class,
                FeaturesCommand.Inspect.class,
                FeaturesCommand.Install.class,
                FeaturesCommand.Migrate.class,
                FeaturesCommand.FinalizeMigration.class,
                FeaturesCommand.PruneLegacy.class,
                FeaturesCommand.Remove.class,
                FeaturesCommand.Detach.class,
                FeaturesCommand.Rollback.class,
                FeaturesCommand.Backups.class
        })
public class FeaturesCommand implements Runnable {
    ModelPipelineRegistry pipelineRegistry = null;

    @Option(names = { "--details" }, description = "Show tags and descriptor metadata")
    boolean verbose;

    @Option(names = { "--paths" }, description = "Show implementation class and code-source paths")
    boolean paths;

    @Option(names = { "--json" }, description = "Print feature discovery as JSON")
    boolean json;

    @Option(names = { "--doctor" }, description = "Inspect runtime extension paths and service entries")
    boolean doctor;

    @Option(names = { "--dir", "--plugin-dir", "--path" }, split = ",",
            description = "Additional extension jar or directory to scan without loading it")
    List<String> scanPaths = new ArrayList<>();

    @Override
    public void run() {
        if (pipelineRegistry == null) {
            System.out.println("Extension pipeline registry is not available.");
            return;
        }
        List<FeatureRow> loadedFeatures = pipelineRegistry.all().stream()
                .map(FeatureInspectionService::featureRow)
                .toList();
        FeatureDoctorReport scanReport = scanPaths.isEmpty() ? null : FeatureInspectionService.inspectConfiguredFeaturePaths(scanPaths);
        List<FeatureRow> scannedFeatures = scanReport == null ? List.of() : FeatureInspectionService.scannedFeatureRows(scanReport);
        FeatureDoctorReport doctorReport = doctor ? FeatureInspectionService.inspectRuntimeFeaturePaths(scanPaths) : null;
        List<FeatureRow> displayFeatures = new ArrayList<>();
        displayFeatures.addAll(loadedFeatures);
        displayFeatures.addAll(scannedFeatures);
        if (json) {
            FeaturePrinter.printJson(displayFeatures, loadedFeatures.size(), scannedFeatures.size(), scanReport, doctorReport);
            return;
        }
        if (doctorReport != null) {
            FeaturePrinter.printDoctor(doctorReport, false);
            System.out.println();
        } else if (scanReport != null) {
            FeaturePrinter.printScanSummary(scanReport);
            System.out.println();
        }
        if (displayFeatures.isEmpty()) {
            System.out.println("No extension features discovered.");
            if (scanPaths.isEmpty()) {
                System.out.println("Install extension jars or packages into ~/.aqli/extensions or set AQLI_EXTENSION_PATH.");
            } else {
                System.out.println("No manifest-declared capabilities were found in the scanned extension paths.");
                System.out.println("Run aqli extensions doctor --dir <path> for validation details.");
            }
            return;
        }

        System.out.printf("%-18s %-22s %-13s %-12s %-15s %-15s %-8s %-14s%n",
                "ID", "NAME", "KIND", "FAMILY", "INPUTS", "OUTPUTS", "PRIOR", "SOURCE");
        System.out.println("-".repeat(126));
        for (FeatureRow pipeline : displayFeatures) {
            System.out.printf("%-18s %-22s %-13s %-12s %-15s %-15s %-8d %-14s%n",
                    FeatureSupport.truncate(pipeline.id(), 18),
                    FeatureSupport.truncate(pipeline.name(), 22),
                    FeatureSupport.truncate(pipeline.kind(), 13),
                    FeatureSupport.truncate(pipeline.family(), 12),
                    FeatureSupport.truncate(String.join(",", pipeline.inputs()), 15),
                    FeatureSupport.truncate(String.join(",", pipeline.outputs()), 15),
                    pipeline.priority(),
                    FeatureSupport.truncate(pipeline.source(), 14));
            if ((verbose || paths)) {
                if (verbose && !pipeline.tags().isEmpty()) {
                    System.out.printf("  tags: %s%n", String.join(", ", pipeline.tags()));
                }
                if (paths) {
                    System.out.printf("  class: %s%n", pipeline.className());
                    System.out.printf("  path:  %s%n", pipeline.codeSource());
                }
                if (verbose && !pipeline.metadata().isEmpty()) {
                    System.out.printf("  metadata: %s%n", pipeline.metadata());
                }
            }
        }
        System.out.printf("%n%d extension feature(s) discovered", displayFeatures.size());
        if (!scanPaths.isEmpty()) {
            System.out.printf(" (%d loaded, %d scanned)", loadedFeatures.size(), scannedFeatures.size());
        }
        System.out.println();
        if (!scanPaths.isEmpty()) {
            System.out.println("Scanned adapters are manifest entries only; install the jar or set AQLI_EXTENSION_PATH to load runtime services.");
        }
    }

    @Command(name = "kinds", aliases = { "templates", "scaffolds" }, mixinStandardHelpOptions = true,
            description = "List extension scaffold kinds and the service contract each kind generates")
    public static class Kinds implements Callable<Integer> {
        @Option(names = { "--json" }, description = "Print scaffold kinds as JSON")
        boolean json;

        @Override
        public Integer call() {
            List<FeatureScaffoldService.ScaffoldKind> kinds = FeatureScaffoldService.scaffoldKinds();
            if (json) {
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("action", "kinds");
                result.put("count", kinds.size());
                result.put("kinds", kinds.stream().map(FeatureScaffoldService.ScaffoldKind::toMap).toList());
                FeatureSupport.printObjectJson(result);
                return 0;
            }

            System.out.println("Extension Scaffold Kinds");
            System.out.println("------------------------");
            System.out.printf("%-14s %-15s %-18s %-18s %s%n",
                    "KIND", "SERVICE", "DEFAULT INPUTS", "DEFAULT OUTPUTS", "USE WHEN");
            System.out.println("-".repeat(112));
            for (FeatureScaffoldService.ScaffoldKind kind : kinds) {
                System.out.printf("%-14s %-15s %-18s %-18s %s%n",
                        FeatureSupport.truncate(kind.kind(), 14),
                        FeatureSupport.truncate(kind.service(), 15),
                        FeatureSupport.truncate(String.join(",", kind.defaultInputs()), 18),
                        FeatureSupport.truncate(String.join(",", kind.defaultOutputs()), 18),
                        FeatureSupport.truncate(kind.summary(), 42));
            }
            System.out.println();
            System.out.println("Examples:");
            for (FeatureScaffoldService.ScaffoldKind kind : kinds) {
                if (kind.exampleCommand() != null && !kind.exampleCommand().isBlank()) {
                    System.out.printf("  %-14s %s%n", kind.kind(), kind.exampleCommand());
                }
            }
            System.out.println();
            System.out.println("Tip: pipeline creates ModelPipeline, model-family creates ModelFamilyPlugin, and the other common kinds create FeatureAdapter.");
            return 0;
        }
    }

    @Command(name = "index", aliases = { "generate-index", "aot-index" }, mixinStandardHelpOptions = true,
            description = "Generate an extension inventory for launchers, CI, and GraalVM native-image builds")
    public static class Index implements Callable<Integer> {
        @Option(names = { "--dir", "--plugin-dir", "--path" }, split = ",",
                description = "Additional extension jar or directory to include in the index")
        List<String> featurePaths = new ArrayList<>();

        @Option(names = { "--strict" }, description = "Return non-zero for warnings as well as errors")
        boolean strict;

        @Option(names = { "--output", "-o" }, description = "Write the JSON index to a file; use '-' for stdout")
        String output;

        @Option(names = { "--json" }, description = "Print the JSON index to stdout")
        boolean json;

        @Override
        public Integer call() {
            try {
                FeatureDoctorReport report = FeatureInspectionService.inspectFeatureRoots(FeatureSupport.runtimeFeatureRoots(featurePaths));
                Map<String, Object> index = FeatureExtensionIndexService.extensionIndex(report, strict);
                boolean stdoutOutput = output != null && "-".equals(output.trim());
                if (json || stdoutOutput) {
                    FeatureSupport.printObjectJson(index);
                }
                if (output != null && !output.isBlank() && !stdoutOutput) {
                    Path target = FeatureSupport.normalize(Path.of(output.trim()));
                    Path parent = target.getParent();
                    if (parent != null) {
                        Files.createDirectories(parent);
                    }
                    Files.writeString(
                            target,
                            FeatureSupport.objectJson(index) + System.lineSeparator(),
                            StandardCharsets.UTF_8,
                            StandardOpenOption.CREATE,
                            StandardOpenOption.TRUNCATE_EXISTING);
                    if (!json) {
                        FeaturePrinter.printIndexSummary(report, strict, target);
                    }
                } else if (!json && !stdoutOutput) {
                    FeaturePrinter.printIndexSummary(report, strict, null);
                    System.out.println("Use --json to print the index or --output aqli-extensions.index.json to save it.");
                }
                return report.validationSummary(strict).exitCode();
            } catch (Exception e) {
                if (json) {
                    FeatureSupport.printErrorJson("index", e.getMessage());
                } else {
                    System.err.println("Failed to generate extension index: " + e.getMessage());
                }
                return 1;
            }
        }
    }

    @Command(name = "init", aliases = { "new" }, mixinStandardHelpOptions = true,
            description = "Scaffold an out-of-core extension project")
    public static class Init implements Callable<Integer> {
        @Parameters(index = "0", paramLabel = "<dir>", description = "Directory for the new extension project")
        String targetDir;

        @Option(names = { "--id" }, description = "Extension package id (default: directory name)")
        String featureId;

        @Option(names = { "--kind", "--adapter-kind", "--capability-kind" },
                description = "Capability kind: pipeline, model-family, training, optimization, quantization, backend, exporter, dataset, evaluator")
        String kind = FeatureAdapterKinds.PIPELINE;

        @Option(names = { "--pipeline-id" }, description = "Pipeline id selected by aqli run --pipeline")
        String pipelineId;

        @Option(names = { "--adapter-id", "--capability-id" }, description = "Adapter/capability id for non-pipeline extensions")
        String adapterId;

        @Option(names = { "--model-family-id", "--family-id" },
                description = "Model-family id for --kind model-family (default: --id or directory name)")
        String modelFamilyId;

        @Option(names = { "--model-type" }, split = ",",
                description = "Hugging Face config.model_type values claimed by --kind model-family")
        List<String> modelTypes = new ArrayList<>();

        @Option(names = { "--architecture", "--architecture-class" }, split = ",",
                description = "Hugging Face architecture class names claimed by --kind model-family")
        List<String> architectureClassNames = new ArrayList<>();

        @Option(names = { "--capability" }, split = ",",
                description = "Model-family capabilities such as causal_lm, tokenizer, gguf, onnx, vision")
        List<String> modelFamilyCapabilities = new ArrayList<>();

        @Option(names = { "--tokenizer-kind" },
                description = "Tokenizer descriptor for --kind model-family: hf-bpe, sentencepiece, wordpiece, custom, none")
        String tokenizerKind;

        @Option(names = { "--tokenizer-metadata-status" },
                description = "Tokenizer metadata status for --kind model-family: ready or pending")
        String tokenizerMetadataStatus;

        @Option(names = { "--tokenizer-pending-reason", "--tokenizer-metadata-pending-reason" },
                description = "Reason used when tokenizer metadata status is pending")
        String tokenizerMetadataPendingReason;

        @Option(names = { "--bundle-profile" },
                description = "Model-family bundle profile metadata: core, direct, vlm, embedding, research, optional")
        String bundleProfile;

        @Option(names = { "--name" }, description = "Human-readable feature name")
        String displayName;

        @Option(names = { "--package" }, description = "Java package for the pipeline class")
        String packageName;

        @Option(names = { "--class" }, description = "Java pipeline or adapter class name")
        String className;

        @Option(names = { "--family" }, description = "Capability family, such as ocr, tts, asr, vision, audio, eval, training")
        String family;

        @Option(names = { "--input" }, split = ",", description = "Pipeline modalities or adapter inputs")
        List<String> inputModalities = new ArrayList<>();

        @Option(names = { "--output" }, split = ",", description = "Pipeline modalities or adapter outputs")
        List<String> outputModalities = new ArrayList<>();

        @Option(names = { "--target" }, split = ",", description = "Adapter target list, such as llm, vision, audio, edge")
        List<String> targets = new ArrayList<>();

        @Option(names = { "--tag" }, split = ",", description = "Descriptor tags")
        List<String> tags = new ArrayList<>();

        @Option(names = { "--provider" }, description = "Optional provider hint for the generated descriptor, such as onnx or litert")
        String providerHint;

        @Option(names = { "--format" }, description = "Optional model format hint for the generated descriptor, such as onnx, litert, safetensors, or gguf")
        String formatHint;

        @Option(names = { "--aqli-path" }, description = "Optional local Aqli checkout path to include as a Gradle composite build")
        String aqliPath;

        @Option(names = { "--force" }, description = "Overwrite files that already exist")
        boolean force;

        @Option(names = { "--dry-run" }, description = "Show files that would be written without creating them")
        boolean dryRun;

        @Option(names = { "--json" }, description = "Print scaffold result as JSON")
        boolean json;

        @Override
        public Integer call() {
            try {
                Path root = FeatureSupport.normalize(Path.of(targetDir));
                String id = FeatureScaffoldService.normalizeFeatureId(FeatureSupport.firstNonBlank(featureId, FeatureScaffoldService.fileStem(root), "aqli-extension"));
                String normalizedKind = FeatureAdapterKinds.normalize(kind);
                boolean modelFamilyScaffold = FeatureConstants.MODEL_FAMILY_KIND.equals(normalizedKind);
                boolean pipelineScaffold = !modelFamilyScaffold && FeatureAdapterKinds.PIPELINE.equals(normalizedKind);
                String capabilityId = FeatureScaffoldService.normalizeFeatureId(FeatureSupport.firstNonBlank(
                        modelFamilyScaffold ? modelFamilyId : null,
                        pipelineScaffold ? pipelineId : adapterId,
                        adapterId,
                        pipelineId,
                        id));
                String pipe = pipelineScaffold ? capabilityId : "";
                String name = FeatureSupport.firstNonBlank(displayName, FeatureScaffoldService.titleFromId(id));
                String pkg = FeatureScaffoldService.normalizePackageName(FeatureSupport.firstNonBlank(packageName, FeatureScaffoldService.defaultPackageName(id)));
                String typeName = FeatureScaffoldService.normalizeClassName(FeatureSupport.firstNonBlank(
                        className,
                        FeatureScaffoldService.pascalCase(capabilityId)
                                + (modelFamilyScaffold ? "ModelFamily" : pipelineScaffold ? "Pipeline" : "Adapter")));
                String normalizedFamily = FeatureScaffoldService.normalizeFeatureId(FeatureSupport.firstNonBlank(
                        family,
                        modelFamilyScaffold ? capabilityId : null,
                        pipelineScaffold ? "custom" : normalizedKind));
                List<ModalityType> inputs = pipelineScaffold ? FeatureScaffoldService.parseModalities(inputModalities, "input") : List.of();
                List<ModalityType> outputs = pipelineScaffold ? FeatureScaffoldService.parseModalities(outputModalities, "output") : List.of();
                List<String> adapterInputs = pipelineScaffold
                        ? List.of()
                        : FeatureScaffoldService.normalizeScaffoldTokens(inputModalities, FeatureScaffoldService.defaultAdapterInputs(normalizedKind));
                List<String> adapterOutputs = pipelineScaffold
                        ? List.of()
                        : FeatureScaffoldService.normalizeScaffoldTokens(outputModalities, FeatureScaffoldService.defaultAdapterOutputs(normalizedKind));
                List<String> normalizedFormats = FeatureScaffoldService.normalizeScaffoldTokens(formatHint, List.of());
                List<String> normalizedTargets = FeatureScaffoldService.normalizeScaffoldTokens(targets, List.of());
                List<String> normalizedTags = FeatureManifestSupport.normalizeTags(tags, normalizedFamily, providerHint, formatHint, normalizedKind);
                List<String> normalizedModelTypes = FeatureScaffoldService.normalizeScaffoldTokens(modelTypes, List.of(capabilityId));
                List<String> normalizedArchitectureClasses = FeatureScaffoldService.normalizeCaseSensitiveScaffoldTokens(
                        architectureClassNames,
                        List.of(FeatureScaffoldService.pascalCase(capabilityId) + "ForCausalLM"));
                List<String> normalizedModelFamilyCapabilities =
                        FeatureScaffoldService.normalizeModelFamilyCapabilities(modelFamilyCapabilities, modelFamilyScaffold);
                boolean tokenizerKindNone = FeatureScaffoldService.tokenizerKindNone(tokenizerKind);
                String normalizedTokenizerMetadataStatus = modelFamilyScaffold && tokenizerKindNone
                        && tokenizerMetadataStatus == null
                                ? "pending"
                                : FeatureScaffoldService.normalizeTokenizerMetadataStatus(tokenizerMetadataStatus);
                if ("ready".equals(normalizedTokenizerMetadataStatus) && tokenizerKindNone) {
                    throw new IllegalArgumentException(
                            "Use --tokenizer-metadata-status pending instead of --tokenizer-kind none");
                }
                if ("pending".equals(normalizedTokenizerMetadataStatus)
                        && tokenizerKind != null
                        && !tokenizerKind.isBlank()
                        && !tokenizerKindNone) {
                    throw new IllegalArgumentException(
                            "--tokenizer-kind cannot be combined with --tokenizer-metadata-status pending");
                }
                if ("ready".equals(normalizedTokenizerMetadataStatus)
                        && tokenizerMetadataPendingReason != null
                        && !tokenizerMetadataPendingReason.isBlank()) {
                    throw new IllegalArgumentException(
                            "--tokenizer-pending-reason requires --tokenizer-metadata-status pending");
                }
                String normalizedTokenizerKind = "pending".equals(normalizedTokenizerMetadataStatus)
                        ? ""
                        : FeatureScaffoldService.normalizeTokenizerKind(tokenizerKind);
                String normalizedTokenizerMetadataPendingReason = "pending".equals(normalizedTokenizerMetadataStatus)
                        ? FeatureSupport.firstNonBlank(tokenizerMetadataPendingReason, "tokenizer adapter pending scaffold stabilization")
                        : "";
                String normalizedBundleProfile = FeatureScaffoldService.normalizeFeatureId(FeatureSupport.firstNonBlank(bundleProfile, "optional"));
                Path localAqli = aqliPath == null || aqliPath.isBlank()
                        ? null
                        : FeatureSupport.normalize(Path.of(aqliPath.trim()));

                FeatureScaffoldService.FeatureScaffold scaffold = new FeatureScaffoldService.FeatureScaffold(
                        root,
                        id,
                        normalizedKind,
                        capabilityId,
                        pipe,
                        name,
                        pkg,
                        typeName,
                        normalizedFamily,
                        inputs,
                        outputs,
                        adapterInputs,
                        adapterOutputs,
                        normalizedTags,
                        FeatureManifestSupport.normalizeHint(providerHint),
                        normalizedFormats,
                        normalizedTargets,
                        normalizedModelTypes,
                        normalizedArchitectureClasses,
                        normalizedModelFamilyCapabilities,
                        normalizedTokenizerKind,
                        normalizedTokenizerMetadataStatus,
                        normalizedTokenizerMetadataPendingReason,
                        normalizedBundleProfile,
                        localAqli);
                List<Map<String, Object>> files = FeatureScaffoldService.writeScaffold(scaffold, force, dryRun);

                Map<String, Object> result = new LinkedHashMap<>();
                result.put("action", "init");
                result.put("dry_run", dryRun);
                result.put("root", root.toString());
                result.put("feature_id", id);
                result.put("kind", normalizedKind);
                result.put("capability_id", capabilityId);
                if (modelFamilyScaffold) {
                    result.put("model_family_id", capabilityId);
                    result.put("model_types", normalizedModelTypes);
                    result.put("architecture_classes", normalizedArchitectureClasses);
                    result.put("model_family_capabilities", normalizedModelFamilyCapabilities);
                    result.put("tokenizer_metadata_status", normalizedTokenizerMetadataStatus);
                    if ("ready".equals(normalizedTokenizerMetadataStatus)) {
                        result.put("tokenizer_kind", normalizedTokenizerKind);
                        result.put("tokenizer_kinds", List.of(normalizedTokenizerKind));
                    } else {
                        result.put("tokenizer_metadata_pending_reason", normalizedTokenizerMetadataPendingReason);
                    }
                }
                if (pipelineScaffold) {
                    result.put("pipeline_id", pipe);
                }
                result.put("class", pkg + "." + typeName);
                result.put("files", files);
                if (json) {
                    FeatureSupport.printObjectJson(result);
                } else {
                    System.out.printf("%s extension project: %s%n", dryRun ? "Would scaffold" : "Scaffolded", root);
                    System.out.printf("extension: %s (%s)%n", id, name);
                    System.out.printf("kind:      %s%n", normalizedKind);
                    System.out.printf("capability: %s%n", capabilityId);
                    if (modelFamilyScaffold) {
                        System.out.printf("model family: %s%n", capabilityId);
                        System.out.printf("model types:  %s%n", String.join(", ", normalizedModelTypes));
                        System.out.printf("tokenizer:    %s%n", "ready".equals(normalizedTokenizerMetadataStatus)
                                ? normalizedTokenizerKind
                                : normalizedTokenizerMetadataStatus + " (" + normalizedTokenizerMetadataPendingReason + ")");
                    }
                    if (pipelineScaffold) {
                        System.out.printf("pipeline:  %s%n", pipe);
                    }
                    System.out.printf("class:    %s.%s%n", pkg, typeName);
                    for (Map<String, Object> file : files) {
                        System.out.printf("  %s %s%n", file.get("status"), file.get("path"));
                    }
                    System.out.println();
                    System.out.println("Next:");
                    System.out.println("  " + FeatureScaffoldService.scaffoldBuildCommand(scaffold));
                    if (modelFamilyScaffold) {
                        System.out.printf("  aqli extensions inspect lib/build/libs/%s-0.1.0-SNAPSHOT.jar --strict%n", id);
                        System.out.printf("  aqli extensions install lib/build/libs/%s-0.1.0-SNAPSHOT.jar --plugin-dir ~/.aqli/plugins --force%n", id);
                        System.out.println("  AQLI_PLUGIN_DIRS=~/.aqli/plugins aqli modules --doctor");
                    } else {
                        System.out.printf("  aqli extensions inspect lib/build/libs/%s-0.1.0-SNAPSHOT.jar --strict%n", id);
                        System.out.printf("  aqli extensions install lib/build/libs/%s-0.1.0-SNAPSHOT.jar --force%n", id);
                        System.out.println("  aqli extensions doctor --strict");
                    }
                    if (pipelineScaffold) {
                        System.out.printf("  aqli run --model <model> --pipeline %s --prompt \"hello\"%n", pipe);
                    } else if (modelFamilyScaffold) {
                        System.out.printf("  aqli show <model-or-path> --plugin-dir ~/.aqli/plugins --json%n");
                    } else {
                        System.out.println("  aqli extensions --details --paths");
                    }
                }
                return 0;
            } catch (Exception e) {
                if (json) {
                    FeatureSupport.printErrorJson("init", e.getMessage());
                } else {
                    System.err.println("Failed to scaffold feature project: " + e.getMessage());
                }
                return 1;
            }
        }
    }

    @Command(name = "inspect", aliases = { "validate" }, mixinStandardHelpOptions = true,
            description = "Inspect and validate an extension jar or package before installing it")
    public static class Inspect implements Callable<Integer> {
        @Parameters(index = "0", paramLabel = "<jar-or-package>", description = "Extension jar or package zip to inspect")
        String jarPath;

        @Option(names = { "--strict" }, description = "Return non-zero for warnings as well as errors")
        boolean strict;

        @Option(names = { "--json" }, description = "Print inspection result as JSON")
        boolean json;

        @Override
        public Integer call() {
            try {
                Path source = FeatureSupport.normalize(Path.of(jarPath));
                if (!Files.isRegularFile(source)) {
                    throw new IllegalArgumentException("Extension artifact not found: " + source);
                }
                try (FeatureInstallSource input = FeatureInspectionService.resolveExtensionInstallSource(source)) {
                    FeatureJarReport inspected = FeatureInspectionService.inspectJar(input.jarPath()).withPath(input.displayJarPath());
                    FeatureJarReport report = input.packageReport() == null
                            ? FeatureInstallLockService.applyInstallLock(source.getParent(), inspected, FeatureInstallLockService.readInstallLock(source.getParent()))
                            : inspected;
                    FeatureJarValidation validation = FeatureValidationService.validateArtifact(report, input.packageReport(), strict);
                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put("action", "inspect");
                    result.put("path", source.toString());
                    result.put("strict", strict);
                    result.put("status", validation.status());
                    result.put("valid", validation.valid());
                    result.put("errors", validation.errors());
                    result.put("warnings", validation.warnings());
                    result.put("runtime", FeatureSupport.runtimeCompatibilityContext().toMap());
                    if (input.packageReport() != null) {
                        result.put("package", input.packageReport().toMap());
                    }
                    result.put("jar", report.toMap());

                    if (json) {
                        FeatureSupport.printObjectJson(result);
                    } else {
                        if (input.packageReport() != null) {
                            FeaturePrinter.printPackageInspect(input.packageReport());
                            System.out.println();
                        }
                        FeaturePrinter.printInspect(report, validation);
                    }
                    return validation.valid() ? 0 : 1;
                }
            } catch (Exception e) {
                if (json) {
                    FeatureSupport.printErrorJson("inspect", e.getMessage());
                } else {
                    System.err.println("Failed to inspect extension artifact: " + e.getMessage());
                }
                return 1;
            }
        }
    }

    @Command(name = "doctor", mixinStandardHelpOptions = true,
            description = "Validate runtime extension paths and return a CI-friendly status code")
    public static class Doctor implements Callable<Integer> {
        @Option(names = { "--path", "--dir", "--plugin-dir" }, split = ",",
                description = "Additional extension jar or directory path to inspect")
        List<String> featurePaths = new ArrayList<>();

        @Option(names = { "--strict" }, description = "Return non-zero for warnings as well as errors")
        boolean strict;

        @Option(names = { "--json" }, description = "Print doctor report as JSON")
        boolean json;

        @Option(names = { "--repair" }, description = "Refresh feature install locks and remove stale lock entries")
        boolean repair;

        @Option(names = { "--dry-run" }, description = "Preview --repair changes without writing lockfiles")
        boolean dryRun;

        @Override
        public Integer call() {
            try {
                if (dryRun && !repair) {
                    throw new IllegalArgumentException("--dry-run is only valid with --repair");
                }
                List<Path> roots = FeatureSupport.runtimeFeatureRoots(featurePaths);
                FeatureDoctorReport report = FeatureInspectionService.inspectFeatureRoots(roots);
                FeatureLegacyPruneReport legacyMigration = FeatureMigrationService.inspectLegacyMigrationStatus();
                FeatureRepairReport repairReport = null;
                if (repair) {
                    repairReport = FeatureInstallLockService.repairInstallLocks(roots, dryRun);
                    if (!dryRun) {
                        report = FeatureInspectionService.inspectFeatureRoots(roots);
                    }
                }
                FeatureDoctorSummary summary = report.validationSummary(strict);
                if (json) {
                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put("action", "doctor");
                    result.put("strict", strict);
                    result.put("repair_requested", repair);
                    result.put("dry_run", dryRun);
                    if (repairReport != null) {
                        result.put("repair", repairReport.toMap());
                    }
                    result.put("doctor", report.toMap(strict));
                    result.put("legacy_migration", legacyMigration.toStatusMap());
                    FeatureSupport.printObjectJson(result);
                } else {
                    if (repairReport != null) {
                        FeaturePrinter.printRepair(repairReport);
                        System.out.println();
                    }
                    FeaturePrinter.printDoctor(report, strict);
                    FeaturePrinter.printLegacyMigrationStatus(legacyMigration);
                    System.out.printf("%nSummary: %d root(s), %d jar(s), %d ok, %d warning, %d error, %d collision(s), %d ignored legacy path setting(s), %d plugin-ready, %d plugin-not-ready, tokenizer-lock %d ok/%d missing/%d stale%n",
                            summary.roots(),
                            summary.jars(),
                            summary.ok(),
                            summary.warning(),
                            summary.error(),
                            summary.collisions(),
                            summary.ignoredLegacyPaths(),
                            summary.pluginInstallReady(),
                            summary.pluginInstallNotReady(),
                            summary.tokenizerLockOk(),
                            summary.tokenizerLockMissing(),
                            summary.tokenizerLockStale());
                }
                if (repairReport != null && repairReport.hasErrors()) {
                    return 1;
                }
                return summary.exitCode();
            } catch (Exception e) {
                if (json) {
                    FeatureSupport.printErrorJson("doctor", e.getMessage());
                } else {
                    System.err.println("Failed to inspect extension paths: " + e.getMessage());
                }
                return 1;
            }
        }
    }

    @Command(name = "install", mixinStandardHelpOptions = true,
            description = "Install an extension jar or package into Aqli's runtime extension directory")
    public static class Install implements Callable<Integer> {
        @Parameters(index = "0", paramLabel = "<jar-or-package>", description = "Extension jar or package zip to install")
        String jarPath;

        @Option(names = { "--dir" }, description = "Extension directory to install into (default: ~/.aqli/extensions)")
        String outputDir;

        @Option(names = { "--plugin-dir" },
                description = "Plugin directory to install model-family plugins into, such as ~/.aqli/plugins")
        String pluginDir;

        @Option(names = { "--as" }, description = "Installed jar filename (default: source filename)")
        String installedName;

        @Option(names = { "--force" }, description = "Replace an existing installed jar")
        boolean force;

        @Option(names = { "--dry-run" }, description = "Validate and print the destination without copying")
        boolean dryRun;

        @Option(names = { "--allow-no-service" }, description = "Allow jars without a ModelPipeline service entry")
        boolean allowNoService;

        @Option(names = { "--no-backup" }, description = "Do not save a rollback backup when replacing an existing jar")
        boolean noBackup;

        @Option(names = { "--json" }, description = "Print install result as JSON")
        boolean json;

        @Override
        public Integer call() {
            try {
                Path source = FeatureSupport.normalize(Path.of(jarPath));
                if (!Files.isRegularFile(source)) {
                    throw new IllegalArgumentException("Extension artifact not found: " + source);
                }
                if (pluginDir != null && !pluginDir.isBlank() && outputDir != null && !outputDir.isBlank()) {
                    throw new IllegalArgumentException("Use either --dir for extension installs or --plugin-dir for plugin installs, not both");
                }
                try (FeatureInstallSource input = FeatureInspectionService.resolveExtensionInstallSource(source)) {
                    FeatureJarReport report = FeatureInspectionService.inspectJar(input.jarPath()).withPath(input.displayJarPath());
                    if (report.error() != null) {
                        throw new IllegalArgumentException("Extension jar is not readable: " + report.error());
                    }
                    boolean pluginInstall = FeatureSupport.pluginInstallRequested(pluginDir, outputDir, report);
                    FeatureJarValidation validation = FeatureValidationService.validateArtifact(report, input.packageReport(), false);
                    List<String> installErrors = new ArrayList<>(validation.errors());
                    if (input.packageReport() != null) {
                        installErrors.addAll(FeatureValidationService.packageJarConsistencyWarnings(input.packageReport(), report));
                    }
                    if (allowNoService) {
                        installErrors.removeIf(error -> error.contains(FeatureConstants.SERVICE_ENTRY)
                                || error.contains(FeatureConstants.ADAPTER_SERVICE_ENTRY)
                                || error.contains(FeatureConstants.MODEL_FAMILY_SERVICE_ENTRY)
                                || error.contains(FeatureConstants.AQLI_PLUGIN_SERVICE_ENTRY));
                    }
                    if (pluginInstall && FeatureSupport.modelFamilyOnly(report)) {
                        installErrors.addAll(FeatureSupport.modelFamilyPluginInstallReadinessErrors(report));
                    }
                    if (!installErrors.isEmpty()) {
                        throw new IllegalArgumentException(String.join("; ", installErrors));
                    }

                    Path targetDir = FeatureSupport.installTargetDirectory(outputDir, pluginDir, report);
                    String filename = installedName == null || installedName.isBlank()
                            ? input.defaultInstalledName()
                            : installedName.trim();
                    if (!Path.of(filename).getFileName().toString().equals(filename)) {
                        throw new IllegalArgumentException("--as expects a filename, not a path: " + filename);
                    }
                    if (!filename.endsWith(".jar")) {
                        filename = filename + ".jar";
                    }
                    Path target = FeatureSupport.normalize(targetDir.resolve(filename));
                    FeatureSupport.ensureInside(targetDir, target);

                    boolean existed = Files.exists(target);
                    if (existed && !force) {
                        throw new IllegalArgumentException("Extension jar already exists: " + target
                                + " (pass --force to replace)");
                    }

                    FeatureBackupRecord backup = null;
                    boolean wouldBackup = existed && force && !noBackup;
                    Map<String, Object> lockEntry = null;
                    Map<String, Object> plannedLockEntry = null;
                    if (dryRun) {
                        plannedLockEntry = FeatureInstallLockService.installLockEntry(target, input.jarPath(), report, input.packageReport());
                    }
                    if (!dryRun) {
                        Files.createDirectories(targetDir);
                        if (wouldBackup) {
                            backup = FeatureBackupService.createFeatureBackup(targetDir, target, "install-replace");
                        }
                        if (force) {
                            Files.copy(input.jarPath(), target, StandardCopyOption.REPLACE_EXISTING);
                        } else {
                            Files.copy(input.jarPath(), target);
                        }
                        lockEntry = FeatureInstallLockService.writeInstallLockEntry(targetDir, target, FeatureInspectionService.inspectJar(target), input.packageReport());
                    }

                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put("action", "install");
                    result.put("install_mode", pluginInstall ? "plugin" : "extension");
                    result.put("source", source.toString());
                    result.put("target", target.toString());
                    if (pluginInstall) {
                        result.put("plugin_dir", targetDir.toString());
                    }
                    result.put("lockfile", FeatureInstallLockService.installLockPath(targetDir).toString());
                    if (input.packageReport() != null) {
                        result.put("package", input.packageReport().toMap());
                    }
                    result.put("locked", !dryRun);
                    result.put("dry_run", dryRun);
                    result.put("replaced", existed && !dryRun);
                    result.put("would_replace", existed && dryRun && force);
                    result.put("backup_created", backup != null);
                    result.put("would_backup", dryRun && wouldBackup);
                    if (backup != null) {
                        result.put("backup", backup.toMap());
                    }
                    if (lockEntry != null) {
                        result.put("lock_entry", lockEntry);
                    }
                    if (plannedLockEntry != null) {
                        result.put("would_lock_entry", plannedLockEntry);
                    }
                    result.put("jar", report.toMap());
                    if (json) {
                        FeatureSupport.printObjectJson(result);
                    } else {
                        if (input.packageReport() != null) {
                            FeaturePrinter.printPackageInspect(input.packageReport());
                            System.out.println();
                        }
                        System.out.printf("%s %s jar: %s%n",
                                dryRun ? "Would install" : "Installed",
                                pluginInstall ? "plugin" : "extension",
                                target);
                        if (backup != null) {
                            System.out.printf("backup: %s%n", backup.path());
                        } else if (dryRun && wouldBackup) {
                            System.out.println("backup: would create rollback backup before replacing existing jar");
                        }
                        System.out.printf("%s install lock: %s%n", dryRun ? "Would update" : "Updated", FeatureInstallLockService.installLockPath(targetDir));
                        Map<String, Object> effectiveLockEntry = lockEntry == null ? plannedLockEntry : lockEntry;
                        List<String> tokenizerKinds = effectiveLockEntry == null
                                ? List.of()
                                : FeatureManifestSupport.manifestStringList(effectiveLockEntry.get("tokenizer_kinds"));
                        String tokenizerMetadata = FeaturePrinter.tokenizerMetadataLockSummary(effectiveLockEntry);
                        if (!tokenizerMetadata.isBlank()) {
                            System.out.printf("tokenizer metadata: %s%n", tokenizerMetadata);
                        }
                        if (!tokenizerKinds.isEmpty()) {
                            System.out.printf("tokenizer kinds: %s%n", String.join(", ", tokenizerKinds));
                        }
                        if (report.hasManifest()) {
                            System.out.printf("manifest: %s%n", FeatureManifestSupport.manifestSummary(report.manifest()));
                        }
                        for (String provider : report.providers()) {
                            System.out.printf("provider: %s%n", provider);
                        }
                        for (String provider : report.adapterProviders()) {
                            System.out.printf("adapter provider: %s%n", provider);
                        }
                        for (String provider : report.modelFamilyProviders()) {
                            System.out.printf("model-family provider: %s%n", provider);
                        }
                        if (!report.hasServiceEntry() && !FeatureSupport.modelFamilyOnly(report)) {
                            System.out.println("warning: no ModelPipeline service entry found");
                        }
                        if (pluginInstall) {
                            System.out.printf("next: AQLI_PLUGIN_DIRS=%s aqli modules --doctor%n", targetDir);
                            System.out.printf("next: aqli show <model-or-path> --plugin-dir %s --json%n", targetDir);
                        } else if (FeatureSupport.modelFamilyOnly(report)) {
                            System.out.println("warning: model-family-only jars are loaded from plugin directories; pass --plugin-dir ~/.aqli/plugins for runtime use");
                        }
                    }
                    return 0;
                }
            } catch (Exception e) {
                if (json) {
                    FeatureSupport.printErrorJson("install", e.getMessage());
                } else {
                    System.err.println("Failed to install extension artifact: " + e.getMessage());
                }
                return 1;
            }
        }
    }

    @Command(name = "migrate", aliases = { "migration" }, mixinStandardHelpOptions = true,
            description = "Copy legacy ~/.aqli/features jars into the runtime extension directory")
    public static class Migrate implements Callable<Integer> {
        @Option(names = { "--from" }, description = "Legacy extension directory to migrate from (default: ~/.aqli/features)")
        String sourceDir;

        @Option(names = { "--to", "--dir" }, description = "Runtime extension directory to copy into (default: ~/.aqli/extensions)")
        String targetDir;

        @Option(names = { "--force" }, description = "Replace conflicting target jars after creating rollback backups")
        boolean force;

        @Option(names = { "--dry-run" }, description = "Preview migration without copying jars or updating locks")
        boolean dryRun;

        @Option(names = { "--no-backup" }, description = "Do not save rollback backups when --force replaces an existing jar")
        boolean noBackup;

        @Option(names = { "--json" }, description = "Print migration result as JSON")
        boolean json;

        @Override
        public Integer call() {
            try {
                Path source = FeatureSupport.legacyInstallDirectory(sourceDir);
                Path target = FeatureSupport.installDirectory(targetDir);
                FeatureMigrationReport report = FeatureMigrationService.migrateLegacyExtensions(source, target, force, dryRun, noBackup);
                if (json) {
                    FeatureSupport.printObjectJson(report.toMap());
                } else {
                    FeaturePrinter.printMigration(report);
                }
                return report.hasErrors() ? 1 : 0;
            } catch (Exception e) {
                if (json) {
                    FeatureSupport.printErrorJson("migrate", e.getMessage());
                } else {
                    System.err.println("Failed to migrate extension jars: " + e.getMessage());
                }
                return 1;
            }
        }
    }

    @Command(name = "prune-legacy", aliases = { "cleanup-legacy", "prune-migrated" }, mixinStandardHelpOptions = true,
            description = "Archive legacy ~/.aqli/features jars that are already represented by runtime extensions")
    public static class PruneLegacy implements Callable<Integer> {
        @Parameters(index = "0", arity = "0..1", paramLabel = "<target>",
                description = "Optional jar filename, extension id, feature id, pipeline id, or provider class to prune")
        String target;

        @Option(names = { "--from" }, description = "Legacy extension directory to prune from (default: ~/.aqli/features)")
        String sourceDir;

        @Option(names = { "--to", "--dir" }, description = "Runtime extension directory to compare against (default: ~/.aqli/extensions)")
        String targetDir;

        @Option(names = { "--dry-run" }, description = "Preview legacy archive/delete operations without changing files")
        boolean dryRun;

        @Option(names = { "--json" }, description = "Print prune result as JSON")
        boolean json;

        @Override
        public Integer call() {
            try {
                Path source = FeatureSupport.legacyInstallDirectory(sourceDir);
                Path preferred = FeatureSupport.installDirectory(targetDir);
                FeatureLegacyPruneReport report = FeatureMigrationService.pruneLegacyExtensions(source, preferred, target, dryRun);
                if (json) {
                    FeatureSupport.printObjectJson(report.toMap());
                } else {
                    FeaturePrinter.printLegacyPrune(report);
                }
                return report.hasErrors() ? 1 : 0;
            } catch (Exception e) {
                if (json) {
                    FeatureSupport.printErrorJson("prune-legacy", e.getMessage());
                } else {
                    System.err.println("Failed to prune legacy extension jars: " + e.getMessage());
                }
                return 1;
            }
        }
    }

    @Command(name = "finalize-migration", aliases = { "finish-migration", "finalise-migration" }, mixinStandardHelpOptions = true,
            description = "Finalize extension migration by archiving legacy jars already represented in ~/.aqli/extensions")
    public static class FinalizeMigration implements Callable<Integer> {
        @Parameters(index = "0", arity = "0..1", paramLabel = "<target>",
                description = "Optional jar filename, extension id, feature id, pipeline id, or provider class to finalize")
        String target;

        @Option(names = { "--from" }, description = "Legacy extension directory to finalize from (default: ~/.aqli/features)")
        String sourceDir;

        @Option(names = { "--to", "--dir" }, description = "Runtime extension directory to compare against (default: ~/.aqli/extensions)")
        String targetDir;

        @Option(names = { "--dry-run" }, description = "Preview legacy archive/delete operations without changing files")
        boolean dryRun;

        @Option(names = { "--json" }, description = "Print finalize result as JSON")
        boolean json;

        @Override
        public Integer call() {
            try {
                Path source = FeatureSupport.legacyInstallDirectory(sourceDir);
                Path preferred = FeatureSupport.installDirectory(targetDir);
                FeatureLegacyPruneReport report = FeatureMigrationService.pruneLegacyExtensions(
                        source,
                        preferred,
                        target,
                        dryRun,
                        "finalize-migration");
                if (json) {
                    FeatureSupport.printObjectJson(report.toMap("finalize-migration"));
                } else {
                    FeaturePrinter.printFinalizeMigration(report);
                }
                return report.hasErrors() ? 1 : 0;
            } catch (Exception e) {
                if (json) {
                    FeatureSupport.printErrorJson("finalize-migration", e.getMessage());
                } else {
                    System.err.println("Failed to finalize extension migration: " + e.getMessage());
                }
                return 1;
            }
        }
    }

    @Command(name = "remove", aliases = { "uninstall" }, mixinStandardHelpOptions = true,
            description = "Remove an installed runtime extension or detachable plugin jar")
    public static class Remove implements Callable<Integer> {
        @Parameters(index = "0", paramLabel = "<target>",
                description = "Jar filename, extension/model-family id, feature id, pipeline id, or provider class")
        String target;

        @Option(names = { "--dir" }, description = "Extension directory to remove from (default: ~/.aqli/extensions)")
        String featureDir;

        @Option(names = { "--plugin-dir" },
                description = "Plugin directory to remove model-family plugins from, such as ~/.aqli/plugins")
        String pluginDir;

        @Option(names = { "--dry-run" }, description = "Print matched jar without deleting it")
        boolean dryRun;

        @Option(names = { "--no-backup" }, description = "Do not save a rollback backup before deleting the jar")
        boolean noBackup;

        @Option(names = { "--json" }, description = "Print remove result as JSON")
        boolean json;

        @Override
        public Integer call() {
            try {
                boolean explicitPluginDir = pluginDir != null && !pluginDir.isBlank();
                boolean explicitFeatureDir = featureDir != null && !featureDir.isBlank();
                if (explicitPluginDir && explicitFeatureDir) {
                    throw new IllegalArgumentException("Use either --dir for extension removals or --plugin-dir for plugin removals, not both");
                }
                boolean pluginRemove = explicitPluginDir || (!explicitFeatureDir && defaultPluginRemove());
                Path root = pluginRemove ? FeatureSupport.pluginDirectory(pluginDir) : FeatureSupport.installDirectory(featureDir);
                if (!Files.isDirectory(root)) {
                    throw new IllegalArgumentException((pluginRemove ? "Plugin" : "Extension")
                            + " directory does not exist: " + root);
                }

                List<FeatureJarReport> matches = FeatureInspectionService.installedJars(root).stream()
                        .map(FeatureInspectionService::inspectJar)
                        .filter(report -> FeatureInspectionService.matchesTarget(root, report, target))
                        .toList();

                if (matches.isEmpty()) {
                    throw new IllegalArgumentException("No installed "
                            + (pluginRemove ? "plugin" : "extension")
                            + " jar matched: " + target);
                }
                if (matches.size() > 1) {
                    String candidates = matches.stream()
                            .map(FeatureJarReport::path)
                            .reduce((left, right) -> left + ", " + right)
                            .orElse("");
                    throw new IllegalArgumentException("Multiple "
                            + (pluginRemove ? "plugin" : "extension")
                            + " jars matched; use an exact filename: " + candidates);
                }

                FeatureJarReport match = matches.get(0);
                Path jar = FeatureSupport.normalize(Path.of(match.path()));
                FeatureSupport.ensureInside(root, jar);
                FeatureBackupRecord backup = null;
                if (!dryRun) {
                    if (!noBackup) {
                        backup = FeatureBackupService.createFeatureBackup(root, jar, "remove");
                    }
                    Files.delete(jar);
                    FeatureInstallLockService.removeInstallLockEntry(root, jar);
                }

                Map<String, Object> result = new LinkedHashMap<>();
                result.put("action", actionName());
                result.put("remove_mode", pluginRemove ? "plugin" : "extension");
                result.put("target", target);
                result.put("removed", !dryRun);
                result.put("dry_run", dryRun);
                if (pluginRemove) {
                    result.put("plugin_dir", root.toString());
                }
                result.put("lockfile", FeatureInstallLockService.installLockPath(root).toString());
                result.put("backup_created", backup != null);
                result.put("would_backup", dryRun && !noBackup);
                if (backup != null) {
                    result.put("backup", backup.toMap());
                }
                result.put("jar", match.toMap());
                if (json) {
                    FeatureSupport.printObjectJson(result);
                } else {
                    System.out.printf("%s %s jar: %s%n",
                            dryRun ? "Would remove" : "Removed",
                            pluginRemove ? "plugin" : "extension",
                            jar);
                    if (backup != null) {
                        System.out.printf("backup: %s%n", backup.path());
                    } else if (dryRun && !noBackup) {
                        System.out.println("backup: would create rollback backup before deleting jar");
                    }
                    if (match.hasManifest()) {
                        System.out.printf("manifest: %s%n", FeatureManifestSupport.manifestSummary(match.manifest()));
                    }
                }
                return 0;
            } catch (Exception e) {
                if (json) {
                    FeatureSupport.printErrorJson(actionName(), e.getMessage());
                } else {
                    System.err.println("Failed to remove extension/plugin jar: " + e.getMessage());
                }
                return 1;
            }
        }

        protected boolean defaultPluginRemove() {
            return false;
        }

        protected String actionName() {
            return "remove";
        }
    }

    @Command(name = "detach", aliases = { "unplug" }, mixinStandardHelpOptions = true,
            description = "Detach an installed model-family plugin jar from Aqli's plugin directory")
    public static class Detach extends Remove {
        @Override
        protected boolean defaultPluginRemove() {
            return true;
        }

        @Override
        protected String actionName() {
            return "detach";
        }
    }

    @Command(name = "rollback", aliases = { "restore" }, mixinStandardHelpOptions = true,
            description = "Restore an installed extension or model-family plugin jar from its latest rollback backup")
    public static class Rollback implements Callable<Integer> {
        @Parameters(index = "0", paramLabel = "<target>",
                description = "Jar filename, extension id, feature id, pipeline id, provider class, or removed jar filename")
        String target;

        @Option(names = { "--dir" }, description = "Extension directory to restore into (default: ~/.aqli/extensions)")
        String featureDir;

        @Option(names = { "--plugin-dir" },
                description = "Plugin directory to restore model-family plugin jars into, such as ~/.aqli/plugins")
        String pluginDir;

        @Option(names = { "--backup" }, description = "Specific backup jar filename or path to restore (default: latest)")
        String backup;

        @Option(names = { "--dry-run" }, description = "Print the rollback without restoring the jar")
        boolean dryRun;

        @Option(names = { "--json" }, description = "Print rollback result as JSON")
        boolean json;

        @Override
        public Integer call() {
            try {
                boolean explicitPluginDir = pluginDir != null && !pluginDir.isBlank();
                boolean explicitFeatureDir = featureDir != null && !featureDir.isBlank();
                if (explicitPluginDir && explicitFeatureDir) {
                    throw new IllegalArgumentException("Use either --dir for extension rollback or --plugin-dir for plugin rollback, not both");
                }
                boolean pluginRollback = explicitPluginDir;
                Path root = pluginRollback ? FeatureSupport.pluginDirectory(pluginDir) : FeatureSupport.installDirectory(featureDir);
                if (!Files.isDirectory(root)) {
                    throw new IllegalArgumentException((pluginRollback ? "Plugin" : "Extension")
                            + " directory does not exist: " + root);
                }

                Path targetPath;
                String filename;
                Path backupPath;
                try {
                    targetPath = FeatureBackupService.resolveRollbackTarget(root, target);
                    filename = targetPath.getFileName() == null ? targetPath.toString() : targetPath.getFileName().toString();
                    try {
                        backupPath = FeatureBackupService.selectFeatureBackup(root, filename, backup);
                    } catch (IllegalArgumentException e) {
                        FeatureBackupSelection selection = FeatureBackupService.selectFeatureBackupByMetadata(root, target, backup);
                        if (selection == null) {
                            throw e;
                        }
                        targetPath = selection.targetPath();
                        filename = targetPath.getFileName() == null ? targetPath.toString() : targetPath.getFileName().toString();
                        backupPath = selection.backupPath();
                    }
                } catch (IllegalArgumentException e) {
                    FeatureBackupSelection selection = FeatureBackupService.selectFeatureBackupByMetadata(root, target, backup);
                    if (selection == null) {
                        throw e;
                    }
                    targetPath = selection.targetPath();
                    filename = targetPath.getFileName() == null ? targetPath.toString() : targetPath.getFileName().toString();
                    backupPath = selection.backupPath();
                }
                FeatureJarReport backupReport = FeatureInspectionService.inspectJar(backupPath);
                if (!FeatureBackupService.isRollbackFilenameTarget(target, targetPath) && !FeatureInspectionService.matchesTarget(root, backupReport, target)) {
                    FeatureBackupSelection selection = FeatureBackupService.selectFeatureBackupByMetadata(root, target, backup);
                    if (selection == null) {
                        throw new IllegalArgumentException("No rollback backup matched feature target: " + target);
                    }
                    targetPath = selection.targetPath();
                    filename = targetPath.getFileName() == null ? targetPath.toString() : targetPath.getFileName().toString();
                    backupPath = selection.backupPath();
                    backupReport = FeatureInspectionService.inspectJar(backupPath);
                }
                if (backupReport.error() != null && !backupReport.error().isBlank()) {
                    throw new IllegalArgumentException("Backup extension jar is not readable: " + backupReport.error());
                }

                FeatureBackupRecord currentBackup = null;
                if (!dryRun) {
                    Files.createDirectories(root);
                    if (Files.exists(targetPath)) {
                        currentBackup = FeatureBackupService.createFeatureBackup(root, targetPath, "rollback-current");
                    }
                    Files.copy(backupPath, targetPath, StandardCopyOption.REPLACE_EXISTING);
                    FeatureInstallLockService.writeInstallLockEntry(root, targetPath, FeatureInspectionService.inspectJar(targetPath));
                }

                Map<String, Object> result = new LinkedHashMap<>();
                result.put("action", "rollback");
                result.put("rollback_mode", pluginRollback ? "plugin" : "extension");
                result.put("target", target);
                result.put("target_path", targetPath.toString());
                result.put("source_backup", backupPath.toString());
                if (pluginRollback) {
                    result.put("plugin_dir", root.toString());
                }
                result.put("lockfile", FeatureInstallLockService.installLockPath(root).toString());
                result.put("restored", !dryRun);
                result.put("dry_run", dryRun);
                result.put("current_backup_created", currentBackup != null);
                if (currentBackup != null) {
                    result.put("current_backup", currentBackup.toMap());
                }
                result.put("jar", backupReport.toMap());
                if (json) {
                    FeatureSupport.printObjectJson(result);
                } else {
                    System.out.printf("%s %s jar rollback: %s%n",
                            dryRun ? "Would restore" : "Restored",
                            pluginRollback ? "plugin" : "extension",
                            targetPath);
                    System.out.printf("source backup: %s%n", backupPath);
                    if (currentBackup != null) {
                        System.out.printf("current backup: %s%n", currentBackup.path());
                    } else if (dryRun && Files.exists(targetPath)) {
                        System.out.println("current backup: would save current jar before restore");
                    }
                    if (backupReport.hasManifest()) {
                        System.out.printf("manifest: %s%n", FeatureManifestSupport.manifestSummary(backupReport.manifest()));
                    }
                }
                return 0;
            } catch (Exception e) {
                if (json) {
                    FeatureSupport.printErrorJson("rollback", e.getMessage());
                } else {
                    System.err.println("Failed to rollback extension/plugin jar: " + e.getMessage());
                }
                return 1;
            }
        }
    }

    @Command(name = "backups", aliases = { "backup", "history" }, mixinStandardHelpOptions = true,
            description = "List and prune extension or model-family plugin rollback backups")
    public static class Backups implements Callable<Integer> {
        @Parameters(index = "0", arity = "0..1", paramLabel = "<target>",
                description = "Optional jar filename, extension id, feature id, pipeline id, or provider class to filter backups")
        String target;

        @Option(names = { "--dir" }, description = "Extension directory to inspect (default: ~/.aqli/extensions)")
        String featureDir;

        @Option(names = { "--plugin-dir" },
                description = "Plugin directory to inspect for model-family plugin backups, such as ~/.aqli/plugins")
        String pluginDir;

        @Option(names = { "--json" }, description = "Print backup report as JSON")
        boolean json;

        @Option(names = { "--prune" }, description = "Delete older backups after keeping the newest N per jar")
        boolean prune;

        @Option(names = { "--keep" }, description = "Number of newest backups to keep per jar when pruning (default: ${DEFAULT-VALUE})")
        int keep = 5;

        @Option(names = { "--dry-run" }, description = "Preview --prune deletions without deleting backup files")
        boolean dryRun;

        @Override
        public Integer call() {
            try {
                if (dryRun && !prune) {
                    throw new IllegalArgumentException("--dry-run is only valid with --prune");
                }
                if (keep < 0) {
                    throw new IllegalArgumentException("--keep must be >= 0");
                }
                boolean explicitPluginDir = pluginDir != null && !pluginDir.isBlank();
                boolean explicitFeatureDir = featureDir != null && !featureDir.isBlank();
                if (explicitPluginDir && explicitFeatureDir) {
                    throw new IllegalArgumentException("Use either --dir for extension backups or --plugin-dir for plugin backups, not both");
                }
                boolean pluginBackups = explicitPluginDir;
                Path root = pluginBackups ? FeatureSupport.pluginDirectory(pluginDir) : FeatureSupport.installDirectory(featureDir);
                List<FeatureBackupReport> backups = FeatureBackupService.inspectFeatureBackups(root, target);
                FeatureBackupPruneReport pruneReport = null;
                if (prune) {
                    pruneReport = FeatureBackupService.pruneFeatureBackups(backups, keep, dryRun);
                    if (!dryRun) {
                        backups = FeatureBackupService.inspectFeatureBackups(root, target);
                    }
                }

                FeatureBackupSummary summary = FeatureBackupSummary.from(backups);
                if (json) {
                    Map<String, Object> result = new LinkedHashMap<>();
                    result.put("action", "backups");
                    result.put("backup_mode", pluginBackups ? "plugin" : "extension");
                    result.put("root", root.toString());
                    if (pluginBackups) {
                        result.put("plugin_dir", root.toString());
                    }
                    result.put("target", target == null ? "" : target);
                    result.put("prune_requested", prune);
                    result.put("dry_run", dryRun);
                    result.put("summary", summary.toMap());
                    if (pruneReport != null) {
                        result.put("prune", pruneReport.toMap());
                    }
                    result.put("backups", backups.stream().map(FeatureBackupReport::toMap).toList());
                    FeatureSupport.printObjectJson(result);
                } else {
                    if (pruneReport != null) {
                        FeaturePrinter.printBackupPrune(pruneReport);
                        System.out.println();
                    }
                    FeaturePrinter.printBackups(root, target, backups, summary);
                }
                return pruneReport != null && pruneReport.hasErrors() ? 1 : 0;
            } catch (Exception e) {
                if (json) {
                    FeatureSupport.printErrorJson("backups", e.getMessage());
                } else {
                    System.err.println("Failed to inspect extension backups: " + e.getMessage());
                }
                return 1;
            }
        }
    }


    // --- DUMMY CLASSES FOR SPI MIGRATION ---
    public static class FeatureAdapterKinds {
        public static final String PIPELINE = "pipeline";
        public static final String RUNNER = "runner";
        public static final String TRAINING = "training";
        public static final String BACKEND = "backend";
        public static final String CONVERTER = "converter";
        public static final String EXPORTER = "exporter";
        public static final String DATASET = "dataset";
        public static final String EVALUATOR = "evaluator";
        public static final String TOOLING = "tooling";
        public static final String ADAPTER = "adapter";
        public static final String OPTIMIZATION = "optimization";
        public static final String QUANTIZATION = "quantization";
        public static final String CAPABILITY = "capability";
        public static String normalize(String kind) { return kind; }
    }
    public enum ModalityType {
        TEXT, IMAGE, AUDIO, VIDEO, STRUCTURED;
        
    }
    public enum ModelFamilyCapability {
        CHAT, INSTRUCT, COMPLETION;
        
    }
    public interface ModelPipeline {
        String id();
        String version();
        String description();
        int priority();
        PipelineDescriptor descriptor();
    }
    public interface PipelineDescriptor {
        String name();
        String version();
        String description();
        String family();
        java.util.List<ModalityType> inputModalities();
        java.util.List<ModalityType> outputModalities();
        java.util.List<String> tags();
        java.util.Map<String, Object> metadata();
    }
    public interface ModelPipelineRegistry {
        java.util.List<ModelPipeline> all();
        java.util.Optional<ModelPipeline> get(String id);
    }

}
