package tech.kayys.aqli.cli.commands.features;

import java.nio.file.StandardOpenOption;
import java.util.stream.Collectors;
import com.fasterxml.jackson.databind.ObjectMapper;
import tech.kayys.aqli.cli.commands.FeaturesCommand;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Generates Aqli extension project scaffolds, templates, and descriptors.
 */
public final class FeatureScaffoldService {

    private FeatureScaffoldService() {
    }

    public static List<Map<String, Object>> writeScaffold(
            FeatureScaffold scaffold,
            boolean force,
            boolean dryRun) throws java.io.IOException {
        List<ScaffoldFile> files = new ArrayList<>();
        files.add(new ScaffoldFile("settings.gradle.kts", settingsGradle(scaffold)));
        files.add(new ScaffoldFile("gradle.properties", gradleProperties()));
        files.add(new ScaffoldFile("lib/build.gradle.kts", featureBuildGradle(scaffold)));
        files.add(new ScaffoldFile("lib/src/main/java/" + scaffold.packageName().replace('.', '/')
                + "/" + scaffold.className() + ".java",
                scaffold.modelFamily()
                        ? modelFamilyPluginJava(scaffold)
                        : scaffold.pipeline() ? featurePipelineJava(scaffold) : featureAdapterJava(scaffold)));
        files.add(new ScaffoldFile("lib/src/main/resources/"
                + serviceEntry(scaffold),
                scaffold.fqcn() + System.lineSeparator()));
        if (scaffold.modelFamily()) {
            files.add(new ScaffoldFile("lib/src/main/resources/"
                    + FeatureConstants.AQLI_PLUGIN_SERVICE_ENTRY,
                    scaffold.fqcn() + System.lineSeparator()));
            files.add(new ScaffoldFile("lib/src/main/resources/"
                    + FeatureConstants.PLUGIN_DESCRIPTOR_ENTRY,
                    modelFamilyPluginDescriptor(scaffold)));
        }
        files.add(new ScaffoldFile("lib/src/main/resources/" + FeatureConstants.MANIFEST_ENTRY, featureManifest(scaffold)));
        files.add(new ScaffoldFile("README.md", scaffoldReadme(scaffold)));

        List<Map<String, Object>> result = new ArrayList<>();
        for (ScaffoldFile file : files) {
            Path target = FeatureSupport.normalize(scaffold.root().resolve(file.relativePath()));
            FeatureSupport.ensureInside(scaffold.root(), target);
            boolean exists = Files.exists(target);
            String status = dryRun
                    ? exists ? "would-overwrite" : "would-create"
                    : exists ? "overwritten" : "created";
            if (!dryRun) {
                Files.createDirectories(target.getParent());
                if (force) {
                    Files.writeString(target, file.content(), StandardCharsets.UTF_8,
                            StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
                } else {
                    Files.writeString(target, file.content(), StandardCharsets.UTF_8,
                            StandardOpenOption.CREATE_NEW);
                }
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("path", target.toString());
            item.put("status", status);
            result.add(item);
        }
        return result;
    }

    public static String settingsGradle(FeatureScaffold scaffold) {
        StringBuilder text = new StringBuilder();
        text.append("rootProject.name = \"").append(escapeGradle(scaffold.featureId())).append("\"\n");
        text.append("include(\":lib\")\n");
        if (scaffold.aqliPath() != null) {
            String relative = relativePath(scaffold.root(), scaffold.aqliPath());
            text.append("\n");
            text.append("val aqliPath = file(\"").append(escapeGradle(relative)).append("\")\n");
            text.append("if (aqliPath.exists()) {\n");
            text.append("    includeBuild(aqliPath)\n");
            text.append("}\n");
        } else {
            text.append("\n");
            text.append("// Pass --aqli-path when scaffolding to consume a local Aqli checkout as a composite build.\n");
            text.append("// Otherwise publish Aqli SPI to mavenLocal before building this feature.\n");
        }
        return text.toString();
    }

    public static String gradleProperties() {
        return """
                org.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8
                org.gradle.parallel=true
                """;
    }

    public static String featureBuildGradle(FeatureScaffold scaffold) {
        return """
                plugins {
                    `java-library`
                }

                group = "tech.kayys.aqli.extensions"
                version = "0.1.0-SNAPSHOT"

                repositories {
                    mavenCentral()
                    mavenLocal()
                }

                dependencies {
                    api("tech.kayys.aqli:aqli-spi:0.1.0-SNAPSHOT")
                    api("tech.kayys.aqli:aqli-spi-provider:0.1.0-SNAPSHOT")
                    api("tech.kayys.aqli:aqli-spi-inference:0.1.0-SNAPSHOT")
                    api("tech.kayys.aqli:aqli-spi-multimodal:0.1.0-SNAPSHOT")
                    api("tech.kayys.aqli:aqli-spi-model:0.1.0-SNAPSHOT")
                    implementation("io.smallrye.reactive:mutiny:2.5.5")
                    compileOnly("jakarta.enterprise:jakarta.enterprise.cdi-api:4.0.1")

                    testImplementation("org.junit.jupiter:junit-jupiter:5.10.2")
                    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.2")
                }

                java {
                    toolchain {
                        languageVersion = JavaLanguageVersion.of(25)
                    }
                }

                tasks.withType<JavaCompile>().configureEach {
                    options.encoding = "UTF-8"
                    options.compilerArgs.add("--enable-preview")
                    options.compilerArgs.add("--add-modules=jdk.incubator.vector")
                }

                tasks.withType<Test>().configureEach {
                    useJUnitPlatform()
                    jvmArgs("--enable-preview", "--add-modules=jdk.incubator.vector")
                }

                tasks.jar {
                    archiveBaseName = "%s"
                }
                """.formatted(scaffold.featureId());
    }

    public static String serviceEntry(FeatureScaffold scaffold) {
        if (scaffold.modelFamily()) {
            return FeatureConstants.MODEL_FAMILY_SERVICE_ENTRY;
        }
        return scaffold.pipeline() ? FeatureConstants.SERVICE_ENTRY : FeatureConstants.ADAPTER_SERVICE_ENTRY;
    }

    public static String modelFamilyPluginDescriptor(FeatureScaffold scaffold) {
        Map<String, Object> descriptor = new LinkedHashMap<>();
        descriptor.put("id", "model-family/" + scaffold.capabilityId());
        descriptor.put("name", scaffold.displayName());
        descriptor.put("version", "0.1.0-SNAPSHOT");
        descriptor.put("description", "Out-of-core Aqli model-family plugin for " + scaffold.capabilityId());
        descriptor.put("vendor", "External");
        descriptor.put("mainClass", scaffold.fqcn());
        descriptor.put("dependencies", List.of());
        descriptor.put("optionalDependencies", List.of());
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("extensionPoint", FeatureConstants.MODEL_FAMILY_KIND);
        properties.put("bundleProfile", scaffold.bundleProfile());
        properties.put("families", scaffold.modelTypes());
        if (scaffold.tokenizerMetadataReady()) {
            properties.put("tokenizerKind", scaffold.tokenizerKind());
            properties.put("tokenizerKinds", List.of(scaffold.tokenizerKind()));
        } else if (scaffold.tokenizerMetadataPending()) {
            properties.put("tokenizerMetadataStatus", "pending");
            properties.put("tokenizerMetadataPendingReason", scaffold.tokenizerMetadataPendingReason());
        }
        descriptor.put("properties", properties);
        try {
            return new ObjectMapper()
                    .writerWithDefaultPrettyPrinter()
                    .writeValueAsString(descriptor) + System.lineSeparator();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to write plugin descriptor JSON", e);
        }
    }

    public static String featurePipelineJava(FeatureScaffold scaffold) {
        String inputs = modalityJavaList(scaffold.pipelineInputs());
        String outputs = modalityJavaList(scaffold.pipelineOutputs());
        String tags = stringJavaList(scaffold.tags());
        String provider = scaffold.providerHint().isBlank() ? "" : scaffold.providerHint();
        String format = scaffold.formatHint().isBlank() ? "" : scaffold.formatHint();
        return """
                package %s;

                import io.smallrye.mutiny.Uni;
                import jakarta.enterprise.context.ApplicationScoped;
                import tech.kayys.aqli.spi.inference.InferenceResponse;
                                                import tech.kayys.aqli.spi.pipeline.ModelPipelineRequest;
                
                import java.time.Duration;
                import java.util.List;
                import java.util.Locale;
                import java.util.Map;

                @ApplicationScoped
                public class %s implements ModelPipeline {
                    public static final String PIPELINE_ID = "%s";

                    @Override
                    public String id() {
                        return PIPELINE_ID;
                    }

                    @Override
                    public PipelineDescriptor descriptor() {
                        return new PipelineDescriptor(
                                PIPELINE_ID,
                                "%s",
                                "0.1.0",
                                "%s",
                                %s,
                                %s,
                                %s,
                                Map.of(
                                        "source", "external-extension",
                                        "kind", "feature-pipeline",
                                        "provider", "%s",
                                        "format", "%s"));
                    }

                    @Override
                    public int priority() {
                        return 50;
                    }

                    @Override
                    public boolean supports(ModelPipelineRequest request) {
                        if (request == null) {
                            return false;
                        }
                        if (matches(request.parameterText("pipeline").orElse(null))
                                || matches(request.parameterText("feature").orElse(null))
                                || matches(request.factText("pipeline").orElse(null))
                                || matches(request.factText("pipeline_id").orElse(null))) {
                            return true;
                        }
                        return request.parameterBoolean("feature_pipeline") && providerMatches(request) && formatMatches(request);
                    }

                    @Override
                    public Uni<InferenceResponse> infer(ModelPipelineRequest request) {
                        return Uni.createFrom().item(() -> {
                            long started = System.nanoTime();
                            Map<String, Object> metadata = Map.of(
                                    "pipeline", PIPELINE_ID,
                                    "feature", "%s",
                                    "provider", request.providerId() == null ? "" : request.providerId(),
                                    "format", request.factText("format").orElse(""));
                            return InferenceResponse.builder()
                                    .requestId(request.request().getRequestId())
                                    .model(request.request().getModel())
                                    .content("Extension pipeline '%s' is scaffolded. Replace this response with real orchestration.")
                                    .durationMs(Duration.ofNanos(System.nanoTime() - started).toMillis())
                                    .metadata(metadata)
                                    .build();
                        });
                    }

                    private boolean providerMatches(ModelPipelineRequest request) {
                        String expected = "%s";
                        return expected.isBlank()
                                || expected.equalsIgnoreCase(String.valueOf(request.providerId()));
                    }

                    private boolean formatMatches(ModelPipelineRequest request) {
                        String expected = "%s";
                        return expected.isBlank()
                                || request.factText("format")
                                        .map(value -> expected.equalsIgnoreCase(value))
                                        .orElse(false);
                    }

                    private boolean matches(String value) {
                        return value != null
                                && PIPELINE_ID.equals(value.trim().toLowerCase(Locale.ROOT));
                    }
                }
                """.formatted(
                scaffold.packageName(),
                scaffold.className(),
                scaffold.pipelineId(),
                escapeJava(scaffold.displayName()),
                scaffold.family(),
                inputs,
                outputs,
                tags,
                escapeJava(provider),
                escapeJava(format),
                scaffold.featureId(),
                scaffold.pipelineId(),
                escapeJava(provider),
                escapeJava(format));
    }

    public static String featureAdapterJava(FeatureScaffold scaffold) {
        String inputs = stringJavaList(scaffold.inputNames());
        String outputs = stringJavaList(scaffold.outputNames());
        String formats = stringJavaList(scaffold.formatHints());
        String targets = stringJavaList(scaffold.targets());
        String tags = stringJavaList(scaffold.tags());
        String provider = scaffold.providerHint().isBlank() ? "" : scaffold.providerHint();
        String format = scaffold.formatHint().isBlank() ? "" : scaffold.formatHint();
        return """
                package %s;

                import jakarta.enterprise.context.ApplicationScoped;
                import tech.kayys.aqli.spi.feature.FeatureAdapter;
                import tech.kayys.aqli.spi.feature.FeatureAdapterDescriptor;

                import java.util.List;
                import java.util.Map;

                @ApplicationScoped
                public class %s implements FeatureAdapter {
                    public static final String ADAPTER_ID = "%s";

                    @Override
                    public String id() {
                        return ADAPTER_ID;
                    }

                    @Override
                    public FeatureAdapterDescriptor descriptor() {
                        return new FeatureAdapterDescriptor(
                                ADAPTER_ID,
                                "%s",
                                "%s",
                                "0.1.0",
                                "%s",
                                %s,
                                %s,
                                %s,
                                %s,
                                %s,
                                Map.of(
                                        "source", "external-extension",
                                        "provider", "%s",
                                        "format", "%s"));
                    }

                    @Override
                    public int priority() {
                        return 50;
                    }
                }
                """.formatted(
                scaffold.packageName(),
                scaffold.className(),
                scaffold.capabilityId(),
                scaffold.kind(),
                escapeJava(scaffold.displayName()),
                scaffold.family(),
                inputs,
                outputs,
                formats,
                targets,
                tags,
                escapeJava(provider),
                escapeJava(format));
    }

    public static String modelFamilyPluginJava(FeatureScaffold scaffold) {
        String capabilities = modelFamilyCapabilityJavaList(scaffold.modelFamilyCapabilities());
        String modelTypes = stringJavaList(scaffold.modelTypes());
        String architectureClasses = stringJavaList(scaffold.architectureClassNames());
        String tokenizerDescriptors = modelFamilyTokenizerDescriptorJava(scaffold);
        String metadata = modelFamilyMetadataJava(scaffold);
        return """
                package %s;

                                import tech.kayys.aljabr.spi.model.ModelFamilyDescriptor;
                import tech.kayys.aljabr.spi.model.ModelFamilyPlugin;
                import tech.kayys.aljabr.spi.model.ModelTokenizerDescriptor;

                import java.util.List;
                import java.util.Map;

                public final class %s implements ModelFamilyPlugin {
                    public static final String FAMILY_ID = "%s";

                    @Override
                    public ModelFamilyDescriptor descriptor() {
                        return new ModelFamilyDescriptor(
                                FAMILY_ID,
                                "%s",
                                %s,
                                %s,
                                %s,
                                %s);
                    }

                    @Override
                    public List<ModelTokenizerDescriptor> tokenizerDescriptors() {
                        return %s;
                    }
                }
                """.formatted(
                scaffold.packageName(),
                scaffold.className(),
                scaffold.capabilityId(),
                escapeJava(scaffold.displayName()),
                modelTypes,
                architectureClasses,
                capabilities,
                metadata,
                tokenizerDescriptors);
    }

    public static String featureManifest(FeatureScaffold scaffold) {
        Map<String, Object> manifest = new LinkedHashMap<>();
        manifest.put("schema_version", 1);
        manifest.put("id", scaffold.featureId());
        manifest.put("name", scaffold.displayName());
        manifest.put("version", "0.1.0-SNAPSHOT");
        manifest.put("description", scaffold.pipeline()
                ? "Out-of-core Aqli extension pipeline"
                : "Out-of-core Aqli extension adapter");
        manifest.put("source", "external-extension");
        manifest.put("requires", Map.of("aqli_spi", FeatureSupport.runtimeAqliVersion()));
        manifest.put("loading", Map.of(
                "jvm", "service-loader",
                "native_image", "ahead-of-time",
                "native_image_note", "include this extension jar on the native-image build classpath"));
        if (scaffold.modelFamily()) {
            manifest.put("services", Map.of("model_family_plugins", List.of(scaffold.fqcn())));
            Map<String, Object> family = new LinkedHashMap<>();
            family.put("id", scaffold.capabilityId());
            family.put("class", scaffold.fqcn());
            family.put("model_types", scaffold.modelTypes());
            family.put("architecture_classes", scaffold.architectureClassNames());
            family.put("capabilities", scaffold.modelFamilyCapabilities());
            family.put("tokenizer_metadata_status", scaffold.tokenizerMetadataStatus());
            if (scaffold.tokenizerMetadataReady()) {
                family.put("tokenizer_kind", scaffold.tokenizerKind());
                family.put("tokenizer_kinds", List.of(scaffold.tokenizerKind()));
            } else if (scaffold.tokenizerMetadataPending()) {
                family.put("tokenizer_metadata_pending_reason", scaffold.tokenizerMetadataPendingReason());
            }
            family.put("bundle_profile", scaffold.bundleProfile());
            manifest.put("model_families", List.of(family));
        } else if (scaffold.pipeline()) {
            manifest.put("services", Map.of("model_pipelines", List.of(scaffold.fqcn())));
            Map<String, Object> pipeline = new LinkedHashMap<>();
            pipeline.put("id", scaffold.pipelineId());
            pipeline.put("class", scaffold.fqcn());
            pipeline.put("family", scaffold.family());
            pipeline.put("inputs", scaffold.inputNames());
            pipeline.put("outputs", scaffold.outputNames());
            if (!scaffold.providerHint().isBlank()) {
                pipeline.put("provider", scaffold.providerHint());
            }
            if (!scaffold.formatHint().isBlank()) {
                pipeline.put("format", scaffold.formatHint());
            }
            manifest.put("pipelines", List.of(pipeline));
        } else {
            manifest.put("services", Map.of("feature_adapters", List.of(scaffold.fqcn())));
            Map<String, Object> capability = new LinkedHashMap<>();
            capability.put("id", scaffold.capabilityId());
            capability.put("kind", scaffold.kind());
            capability.put("class", scaffold.fqcn());
            capability.put("family", scaffold.family());
            capability.put("inputs", scaffold.inputNames());
            capability.put("outputs", scaffold.outputNames());
            if (!scaffold.formatHints().isEmpty()) {
                capability.put("formats", scaffold.formatHints());
            }
            if (!scaffold.targets().isEmpty()) {
                capability.put("targets", scaffold.targets());
            }
            if (!scaffold.providerHint().isBlank()) {
                capability.put("provider", scaffold.providerHint());
            }
            manifest.put("capabilities", List.of(capability));
        }
        try {
            return new ObjectMapper()
                    .writerWithDefaultPrettyPrinter()
                    .writeValueAsString(manifest) + System.lineSeparator();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to write scaffold manifest JSON", e);
        }
    }

    public static String scaffoldReadme(FeatureScaffold scaffold) {
        if (scaffold.modelFamily()) {
            return """
                    # %s

                    Out-of-core Aqli model-family plugin.

                    This plugin implements `%s`, publishes reusable model metadata through `%s`,
                    and is visible to the core plugin manager through `%s` plus root `%s`:

                    ```text
                    %s
                    %s
                    %s
                    ```

                    ## Build

                    ```bash
                    %s
                    ```

                    ## Attach During Development

                    ```bash
                    aqli modules --doctor --plugin-dir lib/build/libs
                    aqli show <model-or-path> --plugin-dir lib/build/libs --json
                    ```

                    ## Install For Local Reuse

                    ```bash
                    aqli extensions inspect lib/build/libs/%s-0.1.0-SNAPSHOT.jar --strict
                    mkdir -p ~/.aqli/plugins
                    aqli extensions install lib/build/libs/%s-0.1.0-SNAPSHOT.jar --plugin-dir ~/.aqli/plugins --force
                    AQLI_PLUGIN_DIRS=~/.aqli/plugins aqli modules --doctor
                    ```

                    ## Tokenizer Metadata Checks

                    ```bash
                    aqli extensions inspect lib/build/libs/%s-0.1.0-SNAPSHOT.jar --strict --json
                    aqli extensions doctor --plugin-dir lib/build/libs --json
                    ```

                    Before install, JSON `jar.artifact_tokenizer_metadata.tokenizer_metadata_status`
                    reports `ready` or `pending`. After install, `install_lock.tokenizer_metadata_status`
                    and doctor `tokenizer_lock_status` show what production tooling will enforce.

                    Pending tokenizer metadata is valid for development and research scaffolds, but keep
                    pending-tokenizer plugins out of production inference presets until the tokenizer adapter
                    is ready.

                    ## Detach

                    ```bash
                    aqli extensions detach %s --plugin-dir ~/.aqli/plugins
                    ```

                    ## Family Contract

                    Model-family id: `%s`

                    Model types: `%s`

                    Architecture classes: `%s`

                    Capabilities: `%s`

                    Tokenizer metadata: `%s`

                    %s

                    Start with tokenizer/config metadata only. Add direct SafeTensor architecture adapters later
                    when the runtime implementation is ready and validated by `aqli modules --doctor`.
                    """.formatted(
                    scaffold.displayName(),
                    scaffold.fqcn(),
                    FeatureConstants.MODEL_FAMILY_SERVICE_ENTRY,
                    FeatureConstants.AQLI_PLUGIN_SERVICE_ENTRY,
                    FeatureConstants.PLUGIN_DESCRIPTOR_ENTRY,
                    FeatureConstants.MODEL_FAMILY_SERVICE_ENTRY,
                    FeatureConstants.AQLI_PLUGIN_SERVICE_ENTRY,
                    FeatureConstants.PLUGIN_DESCRIPTOR_ENTRY,
                    scaffoldBuildCommand(scaffold),
                    scaffold.featureId(),
                    scaffold.featureId(),
                    scaffold.featureId(),
                    scaffold.capabilityId(),
                    scaffold.capabilityId(),
                    String.join(", ", scaffold.modelTypes()),
                    String.join(", ", scaffold.architectureClassNames()),
                    String.join(", ", scaffold.modelFamilyCapabilities()),
                    modelFamilyTokenizerMetadataSummary(scaffold),
                    modelFamilyTokenizerMetadataReadmeNote(scaffold));
        }
        if (!scaffold.pipeline()) {
            return """
                    # %s

                    Out-of-core Aqli %s extension adapter.

                    ## Build

                    ```bash
                    %s
                    ```

                    ## Validate And Install

                    ```bash
                    aqli extensions inspect lib/build/libs/%s-0.1.0-SNAPSHOT.jar --strict
                    aqli extensions install lib/build/libs/%s-0.1.0-SNAPSHOT.jar --force
                    aqli extensions doctor --strict
                    aqli extensions --details --paths
                    ```

                    ## Adapter Contract

                    This project publishes `%s` through:

                    ```text
                    %s
                    ```

                    The manifest declares capability `%s` with kind `%s`. Domain registries for
                    training, optimization, quantization, backend, exporter, dataset, evaluator, or
                    other adapter families can discover this service and route it into their own APIs.

                    The generated manifest includes `requires.aqli_spi`, service metadata, and an
                    ahead-of-time loading note. `aqli extensions doctor --strict` checks compatibility
                    metadata before the jar is used at runtime, and `aqli extensions index` emits an
                    inventory for JVM launchers or native-image build inputs.
                    """.formatted(
                    scaffold.displayName(),
                    scaffold.kind(),
                    scaffoldBuildCommand(scaffold),
                    scaffold.featureId(),
                    scaffold.featureId(),
                    scaffold.fqcn(),
                    FeatureConstants.ADAPTER_SERVICE_ENTRY,
                    scaffold.capabilityId(),
                    scaffold.kind());
        }
        return """
                # %s

                Out-of-core Aqli extension pipeline.

                ## Build

                ```bash
                %s
                ```

                ## Validate And Install

                ```bash
                aqli extensions inspect lib/build/libs/%s-0.1.0-SNAPSHOT.jar --strict
                aqli extensions install lib/build/libs/%s-0.1.0-SNAPSHOT.jar --force
                aqli extensions doctor --strict
                ```

                ## Run During Development

                ```bash
                aqli run --model <model> --pipeline %s --prompt "hello"
                ```

                The generated pipeline is intentionally conservative. It only handles a request when `--pipeline %s`
                selects it, or after you add model-specific detection in `supports(...)`.

                The generated manifest includes `requires.aqli_spi`, service metadata, and an
                ahead-of-time loading note. `aqli extensions doctor --strict` checks compatibility
                metadata before the jar is used at runtime, and `aqli extensions index` emits an
                inventory for JVM launchers or native-image build inputs.
                """.formatted(
                scaffold.displayName(),
                scaffoldBuildCommand(scaffold),
                scaffold.featureId(),
                scaffold.featureId(),
                scaffold.pipelineId(),
                scaffold.pipelineId());
    }

    public static String scaffoldBuildCommand(FeatureScaffold scaffold) {
        if (scaffold.aqliPath() == null) {
            return "gradle :lib:build";
        }
        String relative = relativePath(scaffold.root(), scaffold.aqliPath()).replace('\\', '/');
        return relative + "/gradlew -p . :lib:build";
    }

    public static List<FeaturesCommand.ModalityType> parseModalities(List<String> values, String label) {
        List<String> source = values == null || values.isEmpty() ? List.of("text") : values;
        List<FeaturesCommand.ModalityType> result = new ArrayList<>();
        for (String raw : source) {
            String normalized = raw == null ? "" : raw.trim().replace('-', '_').toUpperCase(Locale.ROOT);
            if (normalized.isBlank()) {
                continue;
            }
            try {
                result.add(FeaturesCommand.ModalityType.valueOf(normalized));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Unknown " + label + " modality: " + raw);
            }
        }
        return result.isEmpty() ? List.of(FeaturesCommand.ModalityType.TEXT) : List.copyOf(result);
    }

    public static List<String> normalizeScaffoldTokens(String configured, List<String> defaults) {
        return normalizeScaffoldTokens(
                configured == null || configured.isBlank() ? List.of() : List.of(configured),
                defaults);
    }

    public static List<String> normalizeScaffoldTokens(List<String> configured, List<String> defaults) {
        Set<String> values = new LinkedHashSet<>();
        if (configured != null) {
            for (String raw : configured) {
                if (raw == null) {
                    continue;
                }
                for (String part : raw.split(",")) {
                    String normalized = part.trim().toLowerCase(Locale.ROOT)
                            .replaceAll("[^a-z0-9._-]+", "-")
                            .replaceAll("[-_.]{2,}", "-")
                            .replaceAll("^[-_.]+|[-_.]+$", "");
                    if (!normalized.isBlank()) {
                        values.add(normalized);
                    }
                }
            }
        }
        if (values.isEmpty() && defaults != null) {
            for (String fallback : defaults) {
                String normalized = FeatureManifestSupport.normalizeHint(fallback);
                if (!normalized.isBlank()) {
                    values.add(normalized);
                }
            }
        }
        return List.copyOf(values);
    }

    public static List<String> normalizeCaseSensitiveScaffoldTokens(List<String> configured, List<String> defaults) {
        Set<String> values = new LinkedHashSet<>();
        if (configured != null) {
            for (String raw : configured) {
                if (raw == null) {
                    continue;
                }
                for (String part : raw.split(",")) {
                    String normalized = part.trim();
                    if (!normalized.isBlank()) {
                        values.add(normalized);
                    }
                }
            }
        }
        if (values.isEmpty() && defaults != null) {
            for (String fallback : defaults) {
                String normalized = fallback == null ? "" : fallback.trim();
                if (!normalized.isBlank()) {
                    values.add(normalized);
                }
            }
        }
        return List.copyOf(values);
    }

    public static List<String> defaultAdapterInputs(String kind) {
        return switch (FeaturesCommand.FeatureAdapterKinds.normalize(kind)) {
            case FeaturesCommand.FeatureAdapterKinds.TRAINING -> List.of("dataset", "model");
            case FeaturesCommand.FeatureAdapterKinds.BACKEND -> List.of("tensor");
            case FeaturesCommand.FeatureAdapterKinds.DATASET -> List.of("source");
            case FeaturesCommand.FeatureAdapterKinds.EVALUATOR -> List.of("model", "dataset");
            case FeaturesCommand.FeatureAdapterKinds.RUNNER -> List.of("model", "request");
            default -> List.of("model");
        };
    }

    public static List<String> defaultAdapterOutputs(String kind) {
        return switch (FeaturesCommand.FeatureAdapterKinds.normalize(kind)) {
            case FeaturesCommand.FeatureAdapterKinds.TRAINING -> List.of("model", "metrics");
            case FeaturesCommand.FeatureAdapterKinds.BACKEND -> List.of("tensor");
            case FeaturesCommand.FeatureAdapterKinds.CONVERTER, FeaturesCommand.FeatureAdapterKinds.EXPORTER -> List.of("artifact");
            case FeaturesCommand.FeatureAdapterKinds.DATASET -> List.of("dataset");
            case FeaturesCommand.FeatureAdapterKinds.EVALUATOR -> List.of("metrics");
            case FeaturesCommand.FeatureAdapterKinds.RUNNER -> List.of("response");
            case FeaturesCommand.FeatureAdapterKinds.TOOLING, FeaturesCommand.FeatureAdapterKinds.ADAPTER -> List.of("artifact");
            default -> List.of("model");
        };
    }

    public static List<String> normalizeModelFamilyCapabilities(List<String> values, boolean modelFamilyScaffold) {
        if (!modelFamilyScaffold) {
            return List.of();
        }
        List<String> source = values == null || values.isEmpty() ? List.of("tokenizer") : values;
        List<String> capabilities = new ArrayList<>();
        for (String value : source) {
            String normalized = value == null
                    ? ""
                    : value.trim().replace('-', '_').replace('.', '_').toUpperCase(Locale.ROOT);
            if (normalized.isBlank()) {
                continue;
            }
            try {
                FeaturesCommand.ModelFamilyCapability.valueOf(normalized);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Unknown model-family capability: " + value, e);
            }
            if (!capabilities.contains(normalized)) {
                capabilities.add(normalized);
            }
        }
        return capabilities.isEmpty() ? List.of("TOKENIZER") : List.copyOf(capabilities);
    }

    public static String normalizeTokenizerKind(String tokenizerKind) {
        String normalized = normalizeFeatureId(FeatureSupport.firstNonBlank(tokenizerKind, "hf-bpe"));
        return switch (normalized) {
            case "hf", "huggingface", "huggingface-bpe", "bpe", "hf-bpe" -> "hf-bpe";
            case "spm", "sentence-piece", "sentencepiece", "sentencepiece-bpe" -> "sentencepiece";
            case "bert", "word-piece", "wordpiece" -> "wordpiece";
            case "custom", "none" -> normalized;
            default -> throw new IllegalArgumentException("Unknown tokenizer kind: " + tokenizerKind);
        };
    }

    public static String normalizeTokenizerMetadataStatus(String status) {
        String normalized = normalizeFeatureId(FeatureSupport.firstNonBlank(status, "ready"));
        return switch (normalized) {
            case "ready", "complete" -> "ready";
            case "pending", "todo", "not-ready", "not_ready" -> "pending";
            default -> throw new IllegalArgumentException("Unknown tokenizer metadata status: " + status);
        };
    }

    public static boolean tokenizerKindNone(String tokenizerKind) {
        return tokenizerKind != null
                && !tokenizerKind.isBlank()
                && "none".equals(normalizeFeatureId(tokenizerKind));
    }

    public static String modelFamilyCapabilityJavaList(List<String> capabilities) {
        List<String> normalized = capabilities == null || capabilities.isEmpty() ? List.of("TOKENIZER") : capabilities;
        return "List.of(" + normalized.stream()
                .map(capability -> "FeaturesCommand.ModelFamilyCapability." + capability)
                .collect(Collectors.joining(", ")) + ")";
    }

    public static String modelFamilyMetadataJava(FeatureScaffold scaffold) {
        List<String> entries = new ArrayList<>();
        entries.add("\"bundle_profile\", \"" + escapeJava(scaffold.bundleProfile()) + "\"");
        entries.add("\"origin\", \"external/model-family\"");
        if (scaffold.tokenizerMetadataPending()) {
            entries.add("\"tokenizer_metadata_status\", \"pending\"");
            entries.add("\"tokenizer_metadata_pending_reason\", \""
                    + escapeJava(scaffold.tokenizerMetadataPendingReason()) + "\"");
        } else if (scaffold.tokenizerMetadataReady()) {
            entries.add("\"tokenizer_metadata_status\", \"ready\"");
        }
        entries.add("\"version\", \"0.1.0-SNAPSHOT\"");
        return "Map.of(" + String.join(", ", entries) + ")";
    }

    public static String modelFamilyTokenizerMetadataSummary(FeatureScaffold scaffold) {
        if (scaffold.tokenizerMetadataPending()) {
            return "pending (" + scaffold.tokenizerMetadataPendingReason() + ")";
        }
        return "ready (" + scaffold.tokenizerKind() + ")";
    }

    public static String modelFamilyTokenizerMetadataReadmeNote(FeatureScaffold scaffold) {
        if (scaffold.tokenizerMetadataPending()) {
            return "Pending tokenizer metadata intentionally omits tokenizer descriptors until the adapter contract is implemented.";
        }
        return "Ready tokenizer metadata publishes reusable tokenizer descriptors for runtime discovery.";
    }

    public static String modelFamilyTokenizerDescriptorJava(FeatureScaffold scaffold) {
        if (scaffold.tokenizerMetadataPending()) {
            return "List.of()";
        }
        return switch (scaffold.tokenizerKind()) {
            case "hf-bpe" -> "List.of(ModelTokenizerDescriptor.huggingFaceBpe(FAMILY_ID + \"-tokenizer\"))";
            case "sentencepiece" -> "List.of(ModelTokenizerDescriptor.sentencePieceBpe(FAMILY_ID + \"-tokenizer\"))";
            case "wordpiece" -> "List.of(ModelTokenizerDescriptor.wordPiece(FAMILY_ID + \"-tokenizer\"))";
            case "custom" -> "List.of(new ModelTokenizerDescriptor("
                    + "FAMILY_ID + \"-tokenizer\", "
                    + "tech.kayys.aljabr.spi.model.ModelTokenizerKind.CUSTOM, "
                    + "List.of(), "
                    + "Map.of()))";
            case "none" -> "List.of()";
            default -> throw new IllegalArgumentException("Unknown tokenizer kind: " + scaffold.tokenizerKind());
        };
    }

    public static List<ScaffoldKind> scaffoldKinds() {
        return List.of(
                scaffoldKind(
                        FeaturesCommand.FeatureAdapterKinds.PIPELINE,
                        "ModelPipeline",
                        List.of("text"),
                        List.of("text"),
                        List.of(),
                        "multi-step inference orchestration",
                        "aqli extensions init features/aqli-ocr-lab --kind pipeline --pipeline-id ocr-lab --input image,text --output text,document --provider onnx --format onnx"),
                adapterScaffoldKind(
                        FeaturesCommand.FeatureAdapterKinds.TRAINING,
                        List.of("llm", "vision", "audio"),
                        "training loops, LoRA, fine-tuning, experiments",
                        "aqli extensions init features/aqli-lora-lab --kind training --adapter-id lora-trainer --input dataset,model --output model,metrics --target llm"),
                adapterScaffoldKind(
                        FeaturesCommand.FeatureAdapterKinds.OPTIMIZATION,
                        List.of("llm", "edge"),
                        "graph rewrites, pruning, tuning, compile passes",
                        "aqli extensions init features/aqli-opt-lab --kind optimization --adapter-id graph-optimizer --input model --output model --target edge"),
                adapterScaffoldKind(
                        FeaturesCommand.FeatureAdapterKinds.QUANTIZATION,
                        List.of("llm"),
                        "AWQ, GPTQ, INT8, FP8, or format-aware quantizers",
                        "aqli extensions init features/aqli-awq-lab --kind quantization --adapter-id awq-quantizer --input model --output model --target llm --format safetensors,gguf"),
                adapterScaffoldKind(
                        FeaturesCommand.FeatureAdapterKinds.BACKEND,
                        List.of("cpu", "metal", "cuda", "rocm"),
                        "backend bridges, kernels, delegates, device runtimes",
                        "aqli extensions init features/aqli-metal-lab --kind backend --adapter-id metal-backend --input tensor --output tensor --target metal"),
                adapterScaffoldKind(
                        FeaturesCommand.FeatureAdapterKinds.EXPORTER,
                        List.of("onnx", "gguf", "safetensors"),
                        "model or artifact export workflows",
                        "aqli extensions init features/aqli-export-lab --kind exporter --adapter-id onnx-exporter --input model --output artifact --format onnx"),
                adapterScaffoldKind(
                        FeaturesCommand.FeatureAdapterKinds.CONVERTER,
                        List.of("onnx", "gguf", "safetensors"),
                        "model format conversion or migration tools",
                        "aqli extensions init features/aqli-convert-lab --kind converter --adapter-id model-converter --input model --output artifact"),
                adapterScaffoldKind(
                        FeaturesCommand.FeatureAdapterKinds.DATASET,
                        List.of("llm", "vision", "audio"),
                        "dataset loaders, preprocessors, corpus tools",
                        "aqli extensions init features/aqli-data-lab --kind dataset --adapter-id corpus-loader --input source --output dataset --target llm"),
                adapterScaffoldKind(
                        FeaturesCommand.FeatureAdapterKinds.EVALUATOR,
                        List.of("llm", "vision", "audio"),
                        "benchmarks, eval harnesses, scoring tools",
                        "aqli extensions init features/aqli-eval-lab --kind evaluator --adapter-id llm-evaluator --input model,dataset --output metrics --target llm"),
                adapterScaffoldKind(
                        FeaturesCommand.FeatureAdapterKinds.RUNNER,
                        List.of("llm", "vision", "audio"),
                        "runner adapters outside the core provider path",
                        "aqli extensions init features/aqli-runner-lab --kind runner --adapter-id custom-runner --input model,request --output response"),
                adapterScaffoldKind(
                        FeaturesCommand.FeatureAdapterKinds.TOOLING,
                        List.of("research", "ops"),
                        "research, diagnostics, packaging, or ops tooling",
                        "aqli extensions init features/aqli-tools-lab --kind tooling --adapter-id report-tool --input model --output artifact"),
                adapterScaffoldKind(
                        FeaturesCommand.FeatureAdapterKinds.ADAPTER,
                        List.of("custom"),
                        "generic adapter when no common kind fits yet",
                        "aqli extensions init features/aqli-custom-lab --kind adapter --adapter-id custom-adapter --input model --output artifact"),
                scaffoldKind(
                        FeatureConstants.MODEL_FAMILY_KIND,
                        "ModelFamilyPlugin",
                        List.of("config.json", "tokenizer.json"),
                        List.of("ModelFamilyDescriptor", "ModelTokenizerDescriptor"),
                        List.of("llm", "production", "optional"),
                        "detachable model-family metadata, tokenizer descriptors, and optional architecture adapters",
                        "aqli extensions init features/aqli-model-acme --kind model-family --family-id acme --model-type acme --architecture AcmeForCausalLM --capability causal_lm,tokenizer --tokenizer-metadata-status pending --tokenizer-pending-reason scaffold"));
    }

    public static ScaffoldKind adapterScaffoldKind(
            String kind,
            List<String> defaultTargets,
            String summary,
            String exampleCommand) {
        return scaffoldKind(
                FeaturesCommand.FeatureAdapterKinds.normalize(kind),
                "FeatureAdapter",
                defaultAdapterInputs(kind),
                defaultAdapterOutputs(kind),
                defaultTargets,
                summary,
                exampleCommand);
    }

    public static ScaffoldKind scaffoldKind(
            String kind,
            String service,
            List<String> defaultInputs,
            List<String> defaultOutputs,
            List<String> defaultTargets,
            String summary,
            String exampleCommand) {
        return new ScaffoldKind(
                kind,
                service,
                defaultInputs == null ? List.of() : List.copyOf(defaultInputs),
                defaultOutputs == null ? List.of() : List.copyOf(defaultOutputs),
                defaultTargets == null ? List.of() : List.copyOf(defaultTargets),
                summary == null ? "" : summary,
                exampleCommand == null ? "" : exampleCommand);
    }


    public static String fileStem(Path path) {
        Path name = path.getFileName();
        return name == null ? "" : name.toString();
    }

    public static String normalizeFeatureId(String value) {
        String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9._-]+", "-")
                .replaceAll("[-_.]{2,}", "-")
                .replaceAll("^[-_.]+|[-_.]+$", "");
        return normalized.isBlank() ? "aqli-extension" : normalized;
    }

    public static String normalizePackageName(String value) {
        String[] parts = value == null ? new String[0] : value.trim().split("\\.");
        List<String> normalized = new ArrayList<>();
        for (String part : parts) {
            String identifier = javaIdentifier(part, false);
            if (!identifier.isBlank()) {
                normalized.add(identifier);
            }
        }
        if (normalized.isEmpty()) {
            return "tech.kayys.aqli.extensions.custom";
        }
        return String.join(".", normalized);
    }

    public static String normalizeClassName(String value) {
        String candidate = javaIdentifier(value, true);
        return candidate.isBlank() ? "CustomFeaturePipeline" : candidate;
    }

    public static String javaIdentifier(String value, boolean upperFirst) {
        String raw = value == null ? "" : value.trim();
        StringBuilder out = new StringBuilder();
        boolean capitalize = upperFirst;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (Character.isLetterOrDigit(c) || c == '_') {
                char next = capitalize ? Character.toUpperCase(c) : c;
                if (out.isEmpty() && !Character.isJavaIdentifierStart(next)) {
                    out.append('_');
                }
                out.append(Character.isJavaIdentifierPart(next) ? next : '_');
                capitalize = false;
            } else {
                capitalize = upperFirst;
            }
        }
        if (out.isEmpty()) {
            return "";
        }
        if (!Character.isJavaIdentifierStart(out.charAt(0))) {
            out.insert(0, '_');
        }
        return out.toString();
    }

    public static String defaultPackageName(String featureId) {
        String suffix = featureId.replaceFirst("^aqli[-_.]+", "").replaceAll("[^a-zA-Z0-9]+", "");
        if (suffix.isBlank()) {
            suffix = "custom";
        }
        return "tech.kayys.aqli.extensions." + suffix.toLowerCase(Locale.ROOT);
    }

    public static String pascalCase(String value) {
        StringBuilder out = new StringBuilder();
        boolean capitalize = true;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                out.append(capitalize ? Character.toUpperCase(c) : c);
                capitalize = false;
            } else {
                capitalize = true;
            }
        }
        return out.isEmpty() ? "CustomFeature" : out.toString();
    }

    public static String titleFromId(String id) {
        StringBuilder out = new StringBuilder();
        for (String part : id.split("[-_.]+")) {
            if (part.isBlank()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                out.append(part.substring(1));
            }
        }
        return out.isEmpty() ? "Aqli Feature" : out.toString();
    }

    public static String modalityJavaList(List<FeaturesCommand.ModalityType> modalities) {
        return "List.of(" + modalities.stream()
                .map(type -> "FeaturesCommand.ModalityType." + type.name())
                .reduce((left, right) -> left + ", " + right)
                .orElse("FeaturesCommand.ModalityType.TEXT") + ")";
    }

    public static String stringJavaList(List<String> values) {
        return "List.of(" + values.stream()
                .map(value -> "\"" + escapeJava(value) + "\"")
                .reduce((left, right) -> left + ", " + right)
                .orElse("") + ")";
    }

    public static String relativePath(Path root, Path target) {
        try {
            return root.relativize(target).toString();
        } catch (Exception ignored) {
            return target.toString();
        }
    }

    public static String escapeJava(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public static String escapeGradle(String value) {
        return escapeJava(value).replace("$", "\\$");
    }

    public static record FeatureScaffold(
            Path root,
            String featureId,
            String kind,
            String capabilityId,
            String pipelineId,
            String displayName,
            String packageName,
            String className,
            String family,
            List<FeaturesCommand.ModalityType> pipelineInputs,
            List<FeaturesCommand.ModalityType> pipelineOutputs,
            List<String> adapterInputs,
            List<String> adapterOutputs,
            List<String> tags,
            String providerHint,
            List<String> formatHints,
            List<String> targets,
            List<String> modelTypes,
            List<String> architectureClassNames,
            List<String> modelFamilyCapabilities,
            String tokenizerKind,
            String tokenizerMetadataStatus,
            String tokenizerMetadataPendingReason,
            String bundleProfile,
            Path aqliPath) {
        public boolean modelFamily() {
            return FeatureConstants.MODEL_FAMILY_KIND.equals(kind);
        }

        public boolean pipeline() {
            return !modelFamily() && FeaturesCommand.FeatureAdapterKinds.PIPELINE.equals(kind);
        }

        public boolean tokenizerMetadataReady() {
            return "ready".equals(tokenizerMetadataStatus);
        }

        public boolean tokenizerMetadataPending() {
            return "pending".equals(tokenizerMetadataStatus);
        }

        public String fqcn() {
            return packageName + "." + className;
        }

        public String formatHint() {
            return formatHints == null || formatHints.isEmpty() ? "" : formatHints.get(0);
        }

        public List<String> inputNames() {
            return pipeline() ? FeatureInspectionService.modalityNames(pipelineInputs) : adapterInputs;
        }

        public List<String> outputNames() {
            return pipeline() ? FeatureInspectionService.modalityNames(pipelineOutputs) : adapterOutputs;
        }
    }

    public static record ScaffoldKind(
            String kind,
            String service,
            List<String> defaultInputs,
            List<String> defaultOutputs,
            List<String> defaultTargets,
            String summary,
            String exampleCommand) {
        public Map<String, Object> toMap() {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("kind", kind);
            value.put("service", service);
            value.put("default_inputs", defaultInputs);
            value.put("default_outputs", defaultOutputs);
            value.put("default_targets", defaultTargets);
            value.put("summary", summary);
            value.put("example", exampleCommand);
            return value;
        }
    }

    public static record ScaffoldFile(
            String relativePath,
            String content) {
    }

}
