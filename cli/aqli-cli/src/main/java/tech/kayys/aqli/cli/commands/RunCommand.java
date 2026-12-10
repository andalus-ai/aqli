package tech.kayys.aqli.cli.commands;
import tech.kayys.aqli.cli.commands.audio.TtsCliOptionsValidator;
import tech.kayys.aqli.cli.commands.route.RouteReportRunOptions;
import tech.kayys.aqli.cli.commands.pipeline.FeaturePipelineRunOptions;
import tech.kayys.aqli.cli.commands.route.RunnerSelectionRunOptions;
import tech.kayys.aqli.cli.commands.route.SafetensorCompatibilityPreflightValidator;
import tech.kayys.aqli.cli.commands.route.ExecutionRouteTerminalRenderer;
import tech.kayys.aqli.cli.commands.route.GgufRouteAliasPolicy;
import tech.kayys.aqli.cli.commands.route.SafetensorEngineHintPolicy;
import tech.kayys.aqli.cli.commands.route.GgufCliEngineOptionResolver;
import tech.kayys.aqli.cli.commands.route.GgufCliBackendOptionResolver;
import tech.kayys.aqli.sdk.route.*;
import tech.kayys.aqli.safetensor.engine.route.*;

import io.quarkus.arc.Arc;
import io.quarkus.runtime.Quarkus;
import io.quarkus.arc.Unremovable;
import jakarta.enterprise.context.Dependent;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParentCommand;
import picocli.CommandLine.Parameters;
import tech.kayys.aqli.cli.spi.run.RunCapabilityRegistry;
import tech.kayys.aqli.cli.AqliCommand;

import tech.kayys.aqli.model.repo.local.ManifestStore;
import tech.kayys.aqli.onnx.runner.OnnxModelDiagnostics;
import tech.kayys.aqli.onnx.runner.tts.moss.MossTtsOnnxRunner;
import tech.kayys.aqli.onnx.runner.tts.moss.model.MossTtsModelLayout;
import tech.kayys.aqli.onnx.runner.tts.moss.diagnostics.MossTtsModelDiagnostics;
import tech.kayys.aqli.onnx.runner.tts.moss.voice.MossTtsVoiceCatalog;
import tech.kayys.aqli.onnx.runner.tts.moss.codec.MossAudioTokenizerModelLayout;
import tech.kayys.aqli.onnx.runner.tts.moss.codec.MossAudioTokenizerModelLocator;
import tech.kayys.aqli.onnx.runner.PaddleOcrVlOnnxPlanner;
import tech.kayys.aqli.onnx.runner.PaddleOcrVlOnnxProbe;
import tech.kayys.aqli.sdk.runtime.AqliRuntime;
import tech.kayys.aljabr.spi.model.ModelLoader;
import tech.kayys.aqli.sdk.model.ModelResolution;
import tech.kayys.aqli.sdk.exception.SdkException;
import tech.kayys.aqli.safetensor.engine.generation.DirectInferenceEngine;
import tech.kayys.aqli.spi.inference.InferenceRequest;
import tech.kayys.aqli.spi.inference.InferenceResponse;
import tech.kayys.aqli.cli.commands.request.RunRequestBaseAssembler;
import tech.kayys.aqli.cli.commands.request.RunInferenceRequestAssembler;
import tech.kayys.aqli.cli.commands.request.RuntimeRoutingRunRequestConfiguration;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import tech.kayys.aqli.cli.chat.ChatUIRenderer;
import tech.kayys.aqli.cli.chat.OpenAiSseRenderer;
import tech.kayys.aqli.onnx.runner.tts.moss.cache.MossTtsCacheSettings;
import tech.kayys.aqli.onnx.runner.tts.moss.MossTtsOnnxGraphResolver;
import tech.kayys.aqli.onnx.runner.tts.moss.cache.MossTtsOnnxCacheDiagnostics;
import tech.kayys.aqli.onnx.runner.tts.moss.cache.OptimizedCacheDirectoryScanner;
import tech.kayys.aqli.onnx.runner.tts.moss.cache.OptimizedCachePruner;
import tech.kayys.aqli.onnx.runner.tts.moss.cache.MossTtsOptimizedCacheMaintenance;
import tech.kayys.aqli.cli.commands.audio.AudioMetadataReplayCliHandler;
import tech.kayys.aqli.cli.commands.audio.AudioRunRequestParameterMapper;
import tech.kayys.aqli.cli.commands.audio.AudioRunOptions;
import tech.kayys.aqli.cli.commands.generation.GenerationSeedRunOptions;
import tech.kayys.aqli.cli.commands.audio.AudioReplayRunOptions;
import tech.kayys.aqli.cli.commands.image.ImageRunRequestParameterMapper;
import tech.kayys.aqli.cli.commands.image.ImageGenerationRunOptions;
import tech.kayys.aqli.cli.commands.image.ImageMetadataRunOptions;
import tech.kayys.aqli.cli.commands.image.ImageInputCliHandler;
import tech.kayys.aqli.cli.commands.image.VisionInputRunOptions;
import tech.kayys.aqli.cli.commands.ocr.OcrOutputRunOptions;
import tech.kayys.aqli.cli.commands.tts.TtsOperationsRunOptions;
import tech.kayys.aqli.cli.commands.tts.TtsVoiceDiscoveryRunOptions;
import tech.kayys.aqli.cli.commands.plugin.ExternalPluginLoadingRunOptions;
import tech.kayys.aqli.cli.commands.plugin.PromptlessExtensionModelPolicy;
import tech.kayys.aqli.cli.commands.retrieval.RetrievalContextRunOptions;
import tech.kayys.aqli.cli.commands.tools.ToolInvocationRunOptions;
import tech.kayys.aqli.cli.commands.session.ConversationSessionRunOptions;
import tech.kayys.aqli.cli.commands.conversation.SystemPromptRunOptions;
import tech.kayys.aqli.cli.commands.model.FallbackModelRunOptions;
import tech.kayys.aqli.cli.commands.model.ModelRepositoryRunOptions;
import tech.kayys.aqli.cli.commands.model.ModelSourceRunOptions;
import tech.kayys.aqli.cli.commands.model.ModelConversionRunOptions;
import tech.kayys.aqli.cli.commands.model.ModelRoutingRunOptions;
import tech.kayys.aqli.cli.commands.runtime.QuantizationCliRenderer;
import tech.kayys.aqli.cli.commands.runtime.QuantizationRunOptions;
import tech.kayys.aqli.cli.commands.runtime.RuntimeProfileRunOptions;
import tech.kayys.aqli.cli.commands.media.MediaMetadataRunOptions;
import tech.kayys.aqli.cli.commands.media.MediaOutputRunOptions;
import tech.kayys.aqli.cli.commands.presentation.RunPresentationRunOptions;
import tech.kayys.aqli.cli.commands.diagnostics.OnnxDiagnosticsRunOptions;
import tech.kayys.aqli.cli.commands.onnx.OnnxModelVariantRunOptions;
import tech.kayys.aqli.cli.commands.replay.ReplayShellCommandFormatter;
import tech.kayys.aqli.cli.runtime.RunPlatformPreflightCliHandler;
import tech.kayys.aqli.cli.commands.rag.RagRunRequestConfiguration;
import tech.kayys.aqli.cli.commands.tools.ToolRunRequestConfiguration;
import tech.kayys.aqli.cli.util.ExternalModelFamilyPluginScope;
import tech.kayys.aqli.cli.util.PluginAvailabilityChecker;
import tech.kayys.aqli.plugin.kernel.KernelPlatform;
import tech.kayys.aqli.sdk.util.AqliHome;
import tech.kayys.suling.FlacLibraryCheck;
import tech.kayys.suling.audio.FfmpegAudioEncoder;
import tech.kayys.suling.audio.Suling;

/**
 * Run inference command using the AQLI runtime contract.
 * Usage: aqli run --model <model> --prompt <prompt> [--provider
 * litert|llamacpp|gemini] [--stream]
 */
@Dependent
@Unremovable
@Command(name = "run", description = "Run inference using a specified model")
public class RunCommand implements Runnable {
    private Map<String, Object> forcedExecutionRouteMetadata = Map.of();

    @ParentCommand
    AqliCommand parentCommand;

    @Inject
    AqliRuntime sdk;
    @Inject
    PluginAvailabilityChecker pluginChecker;
    @Inject
    ChatUIRenderer uiRenderer;
    @Inject
    DirectInferenceEngine directInferenceEngine;
    @Inject
    Instance<MossTtsOnnxRunner> mossTtsWarmupRunner;

    @Inject
    RunCapabilityRegistry runCapabilityRegistry;

    @picocli.CommandLine.Spec
    private picocli.CommandLine.Model.CommandSpec commandSpec;

    private tech.kayys.aqli.cli.commands.text.TextRunOptions textRunOptions;
    private AudioRunOptions audioRunOptions;
    private GenerationSeedRunOptions generationSeedOptions;
    private tech.kayys.aqli.cli.commands.request.ResponseCacheRunOptions responseCacheOptions;
    private FeaturePipelineRunOptions featurePipelineOptions;
    private AudioReplayRunOptions audioReplayOptions;
    private ImageGenerationRunOptions imageGenerationOptions;
    private VisionInputRunOptions visionInputOptions;
    private OcrOutputRunOptions ocrOutputOptions;
    private TtsOperationsRunOptions ttsOperationsOptions;
    private TtsVoiceDiscoveryRunOptions ttsVoiceDiscoveryOptions;
    private ExternalPluginLoadingRunOptions externalPluginLoadingOptions;
    private RetrievalContextRunOptions retrievalContextOptions;
    private ToolInvocationRunOptions toolInvocationOptions;
    private ConversationSessionRunOptions conversationSessionOptions;
    private SystemPromptRunOptions systemPromptOptions;
    private FallbackModelRunOptions fallbackModelOptions;
    private ModelRepositoryRunOptions modelRepositoryOptions;
    private ModelSourceRunOptions modelSourceOptions;
    private ModelConversionRunOptions modelConversionOptions;
    private ModelRoutingRunOptions modelRoutingOptions;
    private QuantizationRunOptions quantizationOptions;
    private RuntimeProfileRunOptions runtimeProfileOptions;
    private MediaMetadataRunOptions mediaMetadataOptions;
    private MediaOutputRunOptions mediaOutputOptions;
    private ImageMetadataRunOptions imageMetadataOptions;
    private RouteReportRunOptions routeReportOptions;
    private RunnerSelectionRunOptions runnerSelectionOptions;
    private tech.kayys.aqli.cli.commands.engine.EngineSelectionRunOptions engineSelectionOptions;
    private OnnxDiagnosticsRunOptions onnxDiagnosticsOptions;
    private OnnxModelVariantRunOptions onnxModelVariantOptions;
    private RunPresentationRunOptions presentationOptions;

    @Option(names = { "-m", "--model" }, description = "Model ID for repository resolution (e.g., huggingface ID)")
    public String modelId;

    public String modelFile;

    public String modelDir;

    @Option(names = { "-p", "--prompt" }, description = "Input prompt")
    public String prompt;

    String providerId;

    String runner;

    @Option(names = { "-s", "--stream" }, description = "Stream output", defaultValue = "true")
    boolean stream;

    @Option(names = { "--json" }, description = "Enable JSON output mode", defaultValue = "false")
    boolean jsonMode;

    @Option(names = {
            "--enable-json" }, description = "Emit OpenAI-compatible SSE JSON for streamed chunks", defaultValue = "false")
    boolean enableJsonSse;

    String modelPath;

    String convertMode;

    String ggufOutType;

    String format;

    boolean direct;

    String ggufQuant;

    @Option(names = { "--gguf" }, description = "Force GGUF conversion and usage", defaultValue = "false")
    boolean forceGguf;


    String quantizeStrategy;
    int quantizeBits;

    // Stable Diffusion and TTS generation parameter.
    String outputPath;

    String extension;

    String quantizeKv;

    String pluginId;

    boolean runtimeProfile;

    boolean preferAlternateRuntime;

    @Parameters(arity = "0..*", hidden = true)
    List<String> positionalArgs = new ArrayList<>();

    @Override
    public void run() {
        picocli.CommandLine.ParseResult parseResult = commandSpec.commandLine().getParseResult();
        runtimeProfileOptions = runCapabilityRegistry.requiredSnapshot(
                "runtime-profile", parseResult, RuntimeProfileRunOptions.class);
        runtimeProfile = runtimeProfileOptions.enabled();

        quantizationOptions = runCapabilityRegistry.requiredSnapshot(
                "quantization", parseResult, QuantizationRunOptions.class);
        quantizeStrategy = quantizationOptions.strategy();
        quantizeBits = quantizationOptions.bits();
        quantizeKv = quantizationOptions.kvCacheMode();

        textRunOptions = runCapabilityRegistry.requiredSnapshot(
                "text", parseResult, tech.kayys.aqli.cli.commands.text.TextRunOptions.class);

        featurePipelineOptions = runCapabilityRegistry.requiredSnapshot(
                "feature-pipeline", parseResult, FeaturePipelineRunOptions.class);

        generationSeedOptions = runCapabilityRegistry.requiredSnapshot(
                "generation-seed", parseResult, GenerationSeedRunOptions.class);

        responseCacheOptions = runCapabilityRegistry.requiredSnapshot(
                "response-cache", parseResult,
                tech.kayys.aqli.cli.commands.request.ResponseCacheRunOptions.class);

        audioRunOptions = runCapabilityRegistry.requiredSnapshot("audio", parseResult, AudioRunOptions.class);

        audioReplayOptions = runCapabilityRegistry.requiredSnapshot(
                "audio-replay", parseResult, AudioReplayRunOptions.class);

        imageGenerationOptions = runCapabilityRegistry.requiredSnapshot(
                "image-generation", parseResult, ImageGenerationRunOptions.class);

        visionInputOptions = runCapabilityRegistry.requiredSnapshot(
                "vision-input", parseResult, VisionInputRunOptions.class);

        ocrOutputOptions = runCapabilityRegistry.requiredSnapshot(
                "ocr-output", parseResult, OcrOutputRunOptions.class);

        ttsOperationsOptions = runCapabilityRegistry.requiredSnapshot(
                "tts-operations", parseResult, TtsOperationsRunOptions.class);

        ttsVoiceDiscoveryOptions = runCapabilityRegistry.requiredSnapshot(
                "tts-voice-discovery", parseResult, TtsVoiceDiscoveryRunOptions.class);

        externalPluginLoadingOptions = runCapabilityRegistry.requiredSnapshot(
                "external-plugin-loading", parseResult, ExternalPluginLoadingRunOptions.class);

        retrievalContextOptions = runCapabilityRegistry.requiredSnapshot(
                "retrieval-context", parseResult, RetrievalContextRunOptions.class);

        fallbackModelOptions = runCapabilityRegistry.requiredSnapshot(
                "model-fallback", parseResult, FallbackModelRunOptions.class);

        modelSourceOptions = runCapabilityRegistry.requiredSnapshot(
                "model-source", parseResult, ModelSourceRunOptions.class);
        modelFile = modelSourceOptions.modelFile();
        modelDir = modelSourceOptions.modelDirectory();
        modelPath = modelSourceOptions.modelPath();

        modelRepositoryOptions = runCapabilityRegistry.requiredSnapshot(
                "model-repository", parseResult, ModelRepositoryRunOptions.class);

        if (modelRepositoryOptions.force() && modelRepositoryOptions.offline()) {
            throw new picocli.CommandLine.ParameterException(
                    commandSpec.commandLine(),
                    "--force cannot be combined with --offline/--local");
        }

        modelRoutingOptions = runCapabilityRegistry.requiredSnapshot(
                "model-routing", parseResult, ModelRoutingRunOptions.class);
        providerId = modelRoutingOptions.providerId();
        format = modelRoutingOptions.format();

        modelConversionOptions = runCapabilityRegistry.requiredSnapshot(
                "model-conversion", parseResult, ModelConversionRunOptions.class);
        convertMode = modelConversionOptions.convertMode();
        ggufOutType = modelConversionOptions.ggufOutType();
        ggufQuant = modelConversionOptions.ggufQuant();

        systemPromptOptions = runCapabilityRegistry.requiredSnapshot(
                "system-prompt", parseResult, SystemPromptRunOptions.class);

        conversationSessionOptions = runCapabilityRegistry.requiredSnapshot(
                "conversation-session", parseResult, ConversationSessionRunOptions.class);

        toolInvocationOptions = runCapabilityRegistry.requiredSnapshot(
                "tool-invocation", parseResult, ToolInvocationRunOptions.class);

        onnxModelVariantOptions = runCapabilityRegistry.requiredSnapshot(
                "onnx-model-variant", parseResult, OnnxModelVariantRunOptions.class);

        onnxDiagnosticsOptions = runCapabilityRegistry.requiredSnapshot(
                "onnx-diagnostics", parseResult, OnnxDiagnosticsRunOptions.class);

        mediaMetadataOptions = runCapabilityRegistry.requiredSnapshot(
                "media-metadata", parseResult, MediaMetadataRunOptions.class);

        imageMetadataOptions = runCapabilityRegistry.requiredSnapshot(
                "image-metadata", parseResult, ImageMetadataRunOptions.class);

        mediaOutputOptions = runCapabilityRegistry.requiredSnapshot(
                "media-output", parseResult, MediaOutputRunOptions.class);
        outputPath = mediaOutputOptions.outputPath();
        extension = mediaOutputOptions.extension();

        routeReportOptions = runCapabilityRegistry.requiredSnapshot(
                "route-report", parseResult, RouteReportRunOptions.class);

        runnerSelectionOptions = runCapabilityRegistry.requiredSnapshot(
                "runner-selection", parseResult, RunnerSelectionRunOptions.class);
        runner = runnerSelectionOptions.runner();

        engineSelectionOptions = runCapabilityRegistry.requiredSnapshot(
                "engine-selection", parseResult,
                tech.kayys.aqli.cli.commands.engine.EngineSelectionRunOptions.class);
        preferAlternateRuntime = engineSelectionOptions.preferAlternateRuntime();
        direct = engineSelectionOptions.directSafetensor();
        pluginId = engineSelectionOptions.pluginId();

        presentationOptions = runCapabilityRegistry.requiredSnapshot(
                "run-presentation", parseResult, RunPresentationRunOptions.class);

        
        try (ExternalModelFamilyPluginScope ignored =
                ExternalModelFamilyPluginScope.attach(
                        externalPluginLoadingOptions.classpathEntries(),
                        externalPluginLoadingOptions.pluginDirectoryEntries(),
                        RunCommand.class,
                        pluginChecker)) {
            if (parentCommand != null) {
                parentCommand.bootstrapInheritedEnvironment();
            }

            if (!repairOrRejectPositionalArgs()) {
                requestProcessExit(1);
                return;
            }
            var sidecarOperationExitCode =
                    RunMediaSidecarCliHandler.runRequestedOperation(
                            mediaMetadataOptions, imageMetadataOptions, outputPath);
            if (sidecarOperationExitCode.isPresent()) {
                requestProcessExit(sidecarOperationExitCode.getAsInt());
                return;
            }
            if (!loadAudioMetadataReplayIfRequested()) {
                requestProcessExit(1);
                return;
            }
            if (!TtsCliOptionsValidator.validateAudioOptions(audioRunOptions)) {
                requestProcessExit(1);
                return;
            }

            providerId = ModelFormatResolver.normalizeProvider(providerId);
            boolean providerExplicit = providerId != null && !providerId.isBlank();
            boolean requestedProviderExplicit = providerExplicit;
            String requestedProviderId = providerId;
            String requestedFormat = format;
            RunnerRoutePolicy.Selection runnerSelection = RunnerRoutePolicy.select(
                    runner,
                    providerId,
                    format,
                    providerExplicit,
                    preferAlternateRuntime,
                    forceGguf);
            if (!runnerSelection.valid()) {
                System.err.println("Error: " + runnerSelection.error());
                requestProcessExit(1);
                return;
            }
            RunnerRouteReport runnerRouteReport = RunnerRouteReport.from(
                    runner,
                    requestedProviderId,
                    requestedProviderExplicit,
                    requestedFormat,
                    runnerSelection);
            providerId = runnerSelection.providerId();
            format = runnerSelection.format();
            preferAlternateRuntime = runnerSelection.preferAlternateRuntime();
            forceGguf = runnerSelection.forceGguf();
            providerExplicit = providerId != null && !providerId.isBlank();
            boolean preferOnnxResolution = ModelFormatResolver.shouldPreferOnnxResolution(modelId, format, providerId);
            if (preferOnnxResolution) {
                if (!providerExplicit) {
                    providerId = "onnx";
                }
                if (format == null || format.isBlank()) {
                    format = "onnx";
                }
            }

            RunEarlyFastPathCliHandler.CachedLiteRtResult cachedLiteRt =
                    RunEarlyFastPathCliHandler.tryCachedGemma4LiteRt(
                            new RunEarlyFastPathCliHandler.CachedLiteRtRequest(
                                    routeReportOptions.enabled(),
                                    requestedProviderExplicit,
                                    requestedProviderId,
                                    modelId,
                                    modelFile,
                                    modelDir,
                                    modelPath,
                                    preferAlternateRuntime,
                                    standaloneTextRunOptions(),
                                    prompt,
                                    textRunOptions.maxTokens(),
                                    textRunOptions.temperature(),
                                    textRunOptions.topK(),
                                    textRunOptions.topP()),
                            this::requestProcessExit,
                            System::exit);
            if (cachedLiteRt.handled()) {
                providerId = cachedLiteRt.providerId();
                return;
            }

            if (!routeReportOptions.enabled() && explicitLlamaCppEngine()) {
                RunEarlyFastPathCliHandler.SafetensorConversionResult conversion =
                        RunEarlyFastPathCliHandler.prepareLlamaCppSafetensor(
                                new RunEarlyFastPathCliHandler.SafetensorConversionRequest(
                                        modelDir,
                                        modelFile,
                                        modelPath,
                                        modelId,
                                        ggufQuant,
                                        ggufOutType,
                                        quietRouteResolutionOutput()));
                if (!conversion.successful()) {
                    requestProcessExit(1);
                    return;
                }
                modelFile = conversion.modelFile();
                modelId = conversion.modelId();
                modelDir = conversion.modelDir();
                modelPath = conversion.modelPath();
                if (conversion.format() != null) {
                    format = conversion.format();
                }
            }

            if (!routeReportOptions.enabled()
                    && RunLateStandaloneCliHandler.tryGguf(
                            shouldUseStandaloneGgufRun(),
                            buildStandaloneGgufStandaloneRunnerArgs(false),
                            this::requestProcessExit,
                            System::exit)) {
                return;
            }

            // Check plugin availability first
            if (!pluginChecker.hasProviders() && !pluginChecker.hasRunnerPlugins()) {
                System.err.println(pluginChecker.getNoPluginsError());
                System.exit(1);
                return;
            }

            // Auto-detect and display kernel platform
            KernelPlatform detectedPlatform;
            try {
                detectedPlatform = sdk.getPlatformInfo();
            } catch (Throwable t) {
                System.err.println("CRITICAL: Platform detection failed: " + t.getMessage());
                return;
            }
            RunPlatformPreflightCliHandler.Result platformPreflight =
                    RunPlatformPreflightCliHandler.prepare(
                            detectedPlatform,
                            routeReportOptions.enabled(),
                            parentCommand != null && parentCommand.verbose,
                            System.out,
                            System.err);
            if (!platformPreflight.allowed()) {
                requestProcessExit(1);
                return;
            }

            // Check if specific provider is requested but not available
            if (providerExplicit) {
                if (!pluginChecker.hasProvider(providerId)) {
                    System.err.println(pluginChecker.getProviderNotFoundError(providerId));
                    System.exit(1);
                    return;
                }
            }

            boolean customModelPathUsed = false;
            String finalLocalPath = null;
            String requestedModelRef = modelId;
            uiRenderer.setJsonMode(enableJsonSse || jsonMode || ttsVoiceDiscoveryOptions.listVoicesJson() || ocrOutputOptions.structuredJson() || routeReportOptions.enabled());
            if (!quietRouteResolutionOutput()) {
                uiRenderer.printBanner();
            }
            if (isMcpProvider() && !quietRouteResolutionOutput()) {
                System.out.println("MCP provider selected; skipping local model lookup.");
            }
            RunModelSourceResolutionCoordinator.Result modelSourceResolution =
                    RunModelSourceResolutionCoordinator.resolve(
                            new RunModelSourceResolutionCoordinator.Request(
                                    modelId,
                                    new ExplicitModelInputResolver.Options(
                                            modelFile,
                                            modelDir,
                                            modelPath,
                                            modelRepositoryOptions.importModel(),
                                            modelRepositoryOptions.copyModel(),
                                            providerExplicit,
                                            providerId,
                                            format),
                                    quietRouteResolutionOutput(),
                                    jsonMode,
                                    ocrOutputOptions.structuredJson(),
                                    shouldAllowRepositoryResolutionDuringRouteReport(),
                                    isMcpProvider(),
                                    new RunModelPreparationResolver.Options(
                                            modelId,
                                            requestedModelRef,
                                            format,
                                            providerId,
                                            pluginId,
                                            ggufQuant,
                                            ggufOutType,
                                            forceGguf,
                                            modelRepositoryOptions.force(),
                                            providerExplicit,
                                            quietRouteResolutionOutput(),
                                            fallbackModelOptions.modelIds())),
                            sdk,
                            reference -> {
                                try {
                                    return autoPullHfRepositoryForRunIfNeeded(
                                            reference.modelId(), reference.preferredFormat());
                                } catch (Exception repositoryFallbackFailure) {
                                    throw new IllegalStateException(
                                            "Failed to resolve the Hugging Face repository fallback",
                                            repositoryFallbackFailure);
                                }
                            },
                            progress -> {
                                if (quietRouteResolutionOutput()) {
                                    return;
                                }
                                if (progress.getTotal() > 0) {
                                    System.out.printf("\r%s %s %3d%% (%d/%d MB)",
                                            ChatUIRenderer.CYAN + progress.getStatus() + ChatUIRenderer.RESET,
                                            progress.getProgressBar(20), progress.getPercentComplete(),
                                            progress.getCompleted() / 1024 / 1024,
                                            progress.getTotal() / 1024 / 1024);
                                } else {
                                    System.out.print("\r" + ChatUIRenderer.CYAN
                                            + progress.getStatus() + ChatUIRenderer.RESET);
                                }
                            });
            modelSourceResolution.standardOutput().forEach(System.out::println);
            modelSourceResolution.standardError().forEach(System.err::println);
            if (modelSourceResolution.stopped()) {
                return;
            }
            modelId = modelSourceResolution.modelId();
            finalLocalPath = modelSourceResolution.localPath();
            customModelPathUsed = modelSourceResolution.customModelPathUsed();
            providerId = modelSourceResolution.providerId();
            format = modelSourceResolution.format();
            boolean routeReportRepositoryResolutionSkipped =
                    modelSourceResolution.repositoryResolutionSkipped();

            if (!quietRouteResolutionOutput()) {
                tech.kayys.aqli.cli.util.QuantSuggestionDetector.suggestIfNeeded(
                        modelId, finalLocalPath, quantizeStrategy, false);
            }

            RunExecutionRoutePreparationCoordinator.Result routePreparation =
                    RunExecutionRoutePreparationCoordinator.prepare(
                            new RunExecutionRoutePreparationCoordinator.Options(
                                    sdk,
                                    providerId,
                                    modelId,
                                    finalLocalPath,
                                    format,
                                    providerExplicit,
                                    preferAlternateRuntime,
                                    runnerRouteReport,
                                    quietRouteResolutionOutput()),
                            this::isProviderActive,
                            this::isRuntimeRouteActive);
            routePreparation.standardOutput().forEach(System.out::println);
            routePreparation.standardError().forEach(System.err::println);
            if (!routePreparation.allowed()) {
                return;
            }
            providerId = routePreparation.providerId();
            modelId = routePreparation.modelId();
            finalLocalPath = routePreparation.localPath();
            format = routePreparation.format();
            runnerRouteReport = routePreparation.routeReport();

            List<String> normalizedInputImages = ImageInputCliHandler.normalizedPaths(visionInputOptions);
            if (routeReportOptions.enabled()) {
                String routeReportModelId = modelId;
                String routeReportLocalPath = finalLocalPath;
                RunRouteValidationCoordinator.RouteReportResult routeReportResult =
                        RunRouteValidationCoordinator.prepareRouteReport(
                                runnerRouteReport,
                                requestedModelRef,
                                modelId,
                                finalLocalPath,
                                routeExecutionProviderId(providerId, finalLocalPath),
                                format,
                                DirectSafetensorRunCliPolicy.effectiveDirect(
                                        direct, explicitJavaEngine(), finalLocalPath),
                                routeReportOptions.allowPull(),
                                routeReportRepositoryResolutionSkipped,
                                routeReportOptions.requireLocal(),
                                !normalizedInputImages.isEmpty(),
                                visionInputOptions.ocrMode(),
                                report -> RouteBenchmarkProfileCoordinator.applyCachedProfile(
                                        report, requestedModelRef, routeReportModelId, routeReportLocalPath));
                RunResponseContentRenderer.renderJsonPayload(routeReportResult.payload(), System.out, System.err);
                requestProcessExit(routeReportResult.exitCode());
                return;
            }

            if (ttsVoiceDiscoveryOptions.listVoices() || ttsVoiceDiscoveryOptions.listVoicesJson()) {
                requestProcessExit(new MossTtsVoiceCatalogCliHandler(
                        jsonMode, audioRunOptions, ttsVoiceDiscoveryOptions)
                        .printTtsVoices(modelId, finalLocalPath));
                return;
            }

            var ttsOperationExitCode = mossTtsCliDiagnosticsHandler()
                    .runRequestedOperations(modelId, finalLocalPath);
            if (ttsOperationExitCode.isPresent()) {
                requestProcessExit(ttsOperationExitCode.getAsInt());
                return;
            }

            var onnxOperationExitCode = onnxDiagnosticsCliHandler().runRequestedOperations(
                    onnxDiagnosticsOptions,
                    requestedModelRef != null ? requestedModelRef : modelId,
                    finalLocalPath,
                    normalizedInputImages);
            if (onnxOperationExitCode.isPresent()) {
                requestProcessExit(onnxOperationExitCode.getAsInt());
                return;
            }

            List<String> imageValidationErrors = ImageInputCliHandler.validationErrors(normalizedInputImages);
            if (!imageValidationErrors.isEmpty()) {
                imageValidationErrors.forEach(System.err::println);
                requestProcessExit(1);
                return;
            }
            if ((visionInputOptions.ocrMode() || !normalizedInputImages.isEmpty()) && (prompt == null || prompt.isBlank())) {
                prompt = "Extract all text from the image.";
            }
            boolean structuredOcrOutput =
                    (jsonMode
                            || ocrOutputOptions.structuredJson()
                            || (ocrOutputOptions.jsonOutputPath() != null && !ocrOutputOptions.jsonOutputPath().isBlank())
                            || (ocrOutputOptions.overlayOutputPath() != null && !ocrOutputOptions.overlayOutputPath().isBlank()))
                            && (visionInputOptions.ocrMode() || !normalizedInputImages.isEmpty());
            boolean effectiveStream = stream && !structuredOcrOutput;

            boolean promptlessExtensionRun =
                    PromptlessExtensionModelPolicy.allowsPromptlessRun(modelId, finalLocalPath);
            if ((prompt == null || prompt.isBlank()) && !promptlessExtensionRun) {
                System.err.println("Error: --prompt is required for inference.");
                System.err.println("Use --list-voices, --voices-json, --tts-diagnostics, --tts-warmup, --tts-cache-prune, or --onnx-diagnostics to inspect, warm, or maintain without generating output.");
                System.err.println("For OCR/vision models, pass --image /path/to/image.png or --ocr with an image.");
                requestProcessExit(1);
                return;
            }
            if ((prompt == null || prompt.isBlank()) && promptlessExtensionRun) {
                prompt = "";
            }

            if (RunLateStandaloneCliHandler.tryLiteRt(
                    shouldUseStandaloneLiteRtRun(finalLocalPath),
                    LiteRtStandaloneRunArguments.toArgs(
                            finalLocalPath,
                            prompt,
                            textRunOptions.maxTokens(),
                            textRunOptions.temperature(),
                            textRunOptions.topK(),
                            textRunOptions.topP()),
                    LiteRtLmStandaloneRunner::run,
                    this::requestProcessExit,
                    System::exit)) {
                return;
            }

            if (RunLateStandaloneCliHandler.tryGguf(
                    shouldUseStandaloneGgufRun(),
                    buildStandaloneGgufStandaloneRunnerArgs(true),
                    this::requestProcessExit,
                    System::exit)) {
                return;
            }

            if (!mossTtsCliDiagnosticsHandler()
                    .ensureMossTtsCodecAvailableIfNeeded(modelId, finalLocalPath)) {
                requestProcessExit(1);
                return;
            }

            RunRouteValidationCoordinator.PreparedExecutionRoute preparedExecutionRoute =
                    RunRouteValidationCoordinator.prepareExecutionRoute(
                            new RunRouteValidationCoordinator.ExecutionRouteOptions(
                                    runnerRouteReport,
                                    requestedModelRef,
                                    modelId,
                                    finalLocalPath,
                                    providerId,
                                    format,
                                    DirectSafetensorRunCliPolicy.effectiveDirect(
                                            direct, explicitJavaEngine(), finalLocalPath),
                                    !normalizedInputImages.isEmpty(),
                                    visionInputOptions.ocrMode()));
            providerId = preparedExecutionRoute.providerId();
            String executionProviderId = preparedExecutionRoute.executionProviderId();
            RunnerRouteReport effectiveRunnerRouteReport = preparedExecutionRoute.routeReport();
            forcedExecutionRouteMetadata = preparedExecutionRoute.metadata();
            RunRouteValidationCoordinator.ExecutionRouteValidation executionRouteValidation =
                    preparedExecutionRoute.validation();
            if (!executionRouteValidation.allowed()) {
                if (!enableJsonSse) {
                    uiRenderer.printModelInfo(modelId, providerId, format, null, false);
                    printQuantizationInfo();
                }
                executionRouteValidation.messages().forEach(System.err::println);
                requestProcessExit(executionRouteValidation.exitCode());
                return;
            }
            RunProviderHintCliHandler.printCompatibilityHint(providerId, modelId, System.err);

            String requestModelTarget = ModelSourceRoutingPolicy.shouldUseLocalModelPath(executionProviderId, finalLocalPath)
                    ? finalLocalPath
                    : modelId;
            List<tech.kayys.aqli.spi.tool.ToolDefinition> requestedTools =
                    ToolRunRequestConfiguration.loadTools(toolInvocationOptions.toolFiles(), toolInvocationOptions.mcpTools());
            Object requestedToolChoice = ToolRunRequestConfiguration.parseToolChoice(toolInvocationOptions.toolChoice());
            RagRunRequestConfiguration.RagContext ragContext =
                    RagRunRequestConfiguration.load(retrievalContextOptions.contexts(), retrievalContextOptions.files(), retrievalContextOptions.maxChars(), prompt);

            boolean libtorchSafetensorCliBridge = "libtorch".equalsIgnoreCase(providerId)
                    && "safetensor".equalsIgnoreCase(executionProviderId);
            String ggufEngineHint = GgufCliEngineOptionResolver.resolve(engineSelectionOptions.benchmark(), engineSelectionOptions.javaNative(), engineSelectionOptions.llamaCpp(), engineSelectionOptions.engine());
            String effectiveOnnxVariant = onnxModelVariantOptions.variant() == null || onnxModelVariantOptions.variant().isBlank()
                    ? null
                    : PaddleOcrVlOnnxPlanner.normalizeVariant(onnxModelVariantOptions.variant());
            String effectiveTtsVoice = effectiveTtsVoiceSelector();
            String effectiveTtsCodec = audioRunOptions.codec() == null || audioRunOptions.codec().isBlank()
                    ? null
                    : mossTtsCliDiagnosticsHandler()
                            .resolveTtsCodecReference(audioRunOptions.codec());
            boolean directSafetensorEligible = DirectSafetensorRunCliPolicy.shouldUseDirectRun(
                    providerId,
                    finalLocalPath,
                    conversationSessionOptions.sessionId(),
                    textRunOptions.grammar(),
                    prompt,
                    directInferenceEngine() != null);
            boolean directSafetensorSdkRoute = directSafetensorEligible && !effectiveStream;
            String effectiveSystemPrompt = DirectSafetensorRunCliPolicy.effectiveSystemPrompt(
                    systemPromptOptions.systemPrompt(), executionProviderId, finalLocalPath);
            if (directSafetensorSdkRoute) {
                DirectSafetensorRunProfile directProfile =
                        DirectSafetensorRunCliPolicy.profileForProvider(executionProviderId, finalLocalPath);
                if (!DirectSafetensorRoutePolicy.shouldForwardSystemPromptToDirectPath(systemPromptOptions.systemPrompt(), directProfile)) {
                    // Match the former direct runner: retain explicit prompts and Qwen's default,
                    // but do not inject the generic CLI default for other direct model families.
                    effectiveSystemPrompt = null;
                }
            }
            String ragSystemPrompt = RagRunRequestConfiguration.systemPrompt(ragContext);

            InferenceRequest request = RunInferenceRequestAssembler.assemble(
                    new RunInferenceRequestAssembler.Options(
                            new RunRequestBaseAssembler.Options(
                                    requestModelTarget,
                                    prompt,
                                    pluginId,
                                    effectiveStream,
                                    customModelPathUsed,
                                    finalLocalPath,
                                    requestedModelRef),
                            textRunOptions,
                            new RunInferenceRequestAssembler.QuantizationOptions(
                                    quantizeStrategy,
                                    quantizeBits,
                                    quantizeKv),
                            runtimeProfile,
                            new RuntimeRoutingRunRequestConfiguration.Options(
                                    effectiveRunnerRouteReport.toMetadata(),
                                    runner != null && !runner.isBlank(),
                                    effectiveRunnerRouteReport.normalizedRunner(),
                                    ggufEngineHint,
                                    featurePipelineOptions.pipelineId(),
                                    executionProviderId,
                                    libtorchSafetensorCliBridge),
                            new ImageRunRequestParameterMapper.Options(
                                    generationSeedOptions.seed(),
                                    imageGenerationOptions.steps(),
                                    format,
                                    imageGenerationOptions.guidanceScale(),
                                    outputPath,
                                    imageGenerationOptions.width(),
                                    imageGenerationOptions.height(),
                                    normalizedInputImages,
                                    visionInputOptions.ocrMode(),
                                    visionInputOptions.ocrImageTokens(),
                                    visionInputOptions.ocrRawOutput(),
                                    effectiveOnnxVariant,
                                    presentationOptions.raw(),
                                    presentationOptions.debugPrompt()),
                            AudioRunRequestParameterMapper.fromRunOptions(
                                    audioRunOptions, effectiveTtsVoice, effectiveTtsCodec),
                            extension,
                            requestedTools,
                            requestedToolChoice,
                            ragContext,
                            retrievalContextOptions.embeddingModel(),
                            new RunInferenceRequestAssembler.ConversationOptions(
                                    conversationSessionOptions.sessionId(),
                                    effectiveSystemPrompt,
                                    ragSystemPrompt,
                                    prompt),
                            responseCacheOptions.bypassCache()));

            if (!quietRouteResolutionOutput() && !enableJsonSse) {
                uiRenderer.printModelInfo(modelId, providerId, format, null, false);
                printQuantizationInfo();
                if (libtorchSafetensorCliBridge) {
                    forcedExecutionRouteMetadata = ExecutionRouteMetadata.bridgeMetadata();
                    forcedExecutionRouteMetadata =
                            ExecutionRouteMetadata.merge(effectiveRunnerRouteReport.toMetadata(),
                                    forcedExecutionRouteMetadata);
                    printExecutionRouteInfo(forcedExecutionRouteMetadata);
                } else {
                    forcedExecutionRouteMetadata = effectiveRunnerRouteReport.toMetadata();
                }
            }

            if (explicitJavaEngine() && SafetensorRunModelSourceResolver.isSafetensorModelPath(finalLocalPath)
                    && !directSafetensorEligible) {
                System.err.println("Error: --java requested the pure-Java safetensor engine, but it cannot run this request: "
                        + DirectSafetensorRunCliPolicy.declineReason(
                                finalLocalPath,
                                prompt,
                                conversationSessionOptions.sessionId(),
                                textRunOptions.grammar(),
                                directInferenceEngine() != null)
                        + ". Not falling back to libtorch or GGUF; drop --java to allow other routes.");
                requestProcessExit(1);
                return;
            }
            if (directSafetensorSdkRoute) {
                System.err.println("Running pure-Java Safetensors completion through the AQLI SDK...");
                InferenceResponse response = sdk.createCompletion(request);
                if (response == null) {
                    System.err.println("Error: inference returned an empty response.");
                    requestProcessExit(1);
                    return;
                }
                printResponse(response);
                requestProcessExit();
            } else if (effectiveStream) {
                var streamResult = new RunStreamCliHandler(
                        sdk, pluginChecker, uiRenderer, mediaOutputHandler())
                        .execute(
                                new RunStreamCliHandler.Options(
                                        request,
                                        modelId,
                                        format,
                                        providerId,
                                        finalLocalPath,
                                        enableJsonSse,
                                        audioRunOptions.liveAudio(),
                                        isNoBanner() || isNoInfo(),
                                        isNoBanner()),
                                new RunStreamCliHandler.Callbacks(
                                        LlamaCppFallbackCliHandler::fallbackRequest,
                                        this::effectiveExecutionRouteMetadata,
                                        delta -> OpenAiSseRenderer.printDelta(
                                                OpenAiSseRenderer.completionId(request.getRequestId()),
                                                request.getModel(),
                                                delta,
                                                System.out),
                                        () -> OpenAiSseRenderer.printFinal(
                                                OpenAiSseRenderer.completionId(request.getRequestId()),
                                                request.getModel(),
                                                System.out),
                                        error -> RunProviderHintCliHandler.printProviderHintFromError(error, System.err)));
                requestProcessExit(streamResult.failed() ? 1 : 0);
            } else {
                try {
                    InferenceResponse response = sdk.createCompletion(request);
                    if (response == null) {
                        System.err.println("Error: No provider available to handle inference for model '" + modelId
                                + "' (format: " + format + ", provider: " + providerId + ").");
                        requestProcessExit(1);
                        return;
                    }
                    printResponse(response);
                    requestProcessExit();
                } catch (SdkException | RuntimeException createEx) {
                    // Attempt fallback to local llama.cpp provider if available
                    if (LlamaCppFallbackCliHandler.tryFallbackToLlamaCpp(
                            sdk, pluginChecker, createEx, request, this::printResponse, this::requestProcessExit)) {
                        return;
                    }
                    throw createEx;
                }
            }

        } catch (Throwable e) {
            System.err.println("\n[FATAL] RunCommand failed: " + e.getMessage());
            e.printStackTrace(System.err);
            System.exit(1);
        }
    }

    private boolean repairOrRejectPositionalArgs() {
        RunPositionalArgumentPolicy.Result result =
                RunPositionalArgumentPolicy.repair(
                        positionalArgs, outputPath, audioRunOptions, System.err);
        outputPath = result.outputPath();
        audioRunOptions = result.audioOptions();
        positionalArgs = result.positionalArgs();
        return result.accepted();
    }

    private boolean loadAudioMetadataReplayIfRequested() {
        AudioMetadataReplayCliHandler.Result result = AudioMetadataReplayCliHandler.load(
                audioReplayOptions.replayPath(),
                new AudioMetadataReplayCliHandler.RunInputs(
                        modelId,
                        modelDir,
                        modelFile,
                        modelPath,
                        providerId,
                        runner,
                        prompt,
                        outputPath,
                        audioRunOptions));
        if (!result.successful()) {
            System.err.println(result.error());
            return false;
        }
        AudioMetadataReplayCliHandler.RunInputs inputs = result.inputs();
        modelId = inputs.modelId();
        modelDir = inputs.modelDir();
        modelFile = inputs.modelFile();
        modelPath = inputs.modelPath();
        providerId = inputs.providerId();
        runner = inputs.runner();
        prompt = inputs.prompt();
        outputPath = inputs.outputPath();
        audioRunOptions = inputs.audioOptions();
        if (result.sidecarPath() != null && !ttsVoicesJsonOutput()) {
            System.out.println("Loaded TTS replay metadata: " + result.sidecarPath());
        }
        return true;
    }

    TtsVoiceDiscoveryRunOptions ttsVoiceDiscoveryOptions() {
        return ttsVoiceDiscoveryOptions;
    }

    private boolean isNoBanner() {
        return presentationOptions.noBanner() || presentationOptions.onlyText();
    }

    private boolean isNoInfo() {
        return presentationOptions.noInfo() || presentationOptions.onlyText();
    }

    String effectiveTtsVoiceSelector() {
        return audioRunOptions.effectiveVoiceSelector();
    }

    private boolean ttsVoicesJsonOutput() {
        return jsonMode || ttsVoiceDiscoveryOptions.listVoicesJson();
    }

    private boolean quietRouteResolutionOutput() {
        return ttsVoicesJsonOutput() || routeReportOptions.enabled() || isNoBanner();
    }

    boolean shouldAllowRepositoryResolutionDuringRouteReport() {
        return routeReportOptions.allowsRepositoryResolution();
    }

    private String routeExecutionProviderId(String provider, String localPath) {
        return RouteExecutionProviderResolver.resolve(
                provider, localPath, SafetensorCompatibilityPreflightValidator::isSafetensorCheckpointDir, SafetensorCompatibilityPreflightValidator::isSafetensorWeightFile);
    }

    private OnnxDiagnosticsCliHandler onnxDiagnosticsCliHandler() {
        return new OnnxDiagnosticsCliHandler(
                prompt,
                onnxModelVariantOptions.variant(),
                onnxDiagnosticsOptions.probeImageTokens(),
                onnxDiagnosticsOptions.probeDecodeTokens());
    }

    private MossTtsCliDiagnosticsHandler mossTtsCliDiagnosticsHandler() {
        return new MossTtsCliDiagnosticsHandler(
                new MossTtsCliDiagnosticsHandler.Options(
                        jsonMode,
                        prompt,
                        audioRunOptions,
                        ttsOperationsOptions,
                        isOffline(),
                        providerId,
                        extension,
                        outputPath,
                        effectiveTtsVoiceSelector()),
                sdk,
                mossTtsWarmupRunner);
    }

    boolean isOffline() {
        return modelRepositoryOptions != null && modelRepositoryOptions.offline();
    }

    private LocalModelIndex.Entry autoPullHfRepositoryForRunIfNeeded(String requestedModel, String preferredFormat)
            throws Exception {
        return HuggingFaceRunModelFallback.resolve(
                requestedModel,
                preferredFormat,
                new HuggingFaceRunModelFallback.Options(
                        providerId,
                        isMcpProvider(),
                        modelRepositoryOptions.offline(),
                        modelRepositoryOptions.force(),
                        modelRepositoryOptions.branch(),
                        quietRouteResolutionOutput(),
                        ttsVoicesJsonOutput()),
                sdk);
    }


    private void printQuantizationInfo() {
        QuantizationCliRenderer.print(quantizationOptions, isNoBanner());
    }

    private DirectInferenceEngine directInferenceEngine() {
        if (directInferenceEngine != null) {
            return directInferenceEngine;
        }
        try {
            var instance = Arc.container().instance(DirectInferenceEngine.class);
            if (instance != null && instance.isAvailable()) {
                return instance.get();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private boolean isMcpProvider() {
        return providerId != null && "mcp".equalsIgnoreCase(providerId.trim());
    }

    boolean shouldUseStandaloneLiteRtRun(String localPath) {
        return StandaloneRunPolicy.shouldUseLiteRtStandalone(
                routeReportOptions.enabled(),
                Boolean.parseBoolean(System.getProperty("aqli.cli.enable_standalone_litert_fast_path", "true")),
                prompt,
                providerId,
                ModelFormatResolver.looksLikeLiteRtLmPath(localPath),
                StandaloneRunPolicy.isSimpleTextRun(standaloneTextRunOptions()));
    }

    boolean shouldUseStandaloneGgufRun() {
        return StandaloneRunPolicy.shouldUseGgufStandalone(
                routeReportOptions.enabled(),
                prompt,
                providerId,
                GgufRouteAliasPolicy.isProviderAlias(providerId),
                GgufRouteAliasPolicy.isPluginAlias(pluginId),
                hasExplicitGgufEngine(),
                requestsSafetensorModel(),
                explicitLlamaCppEngine(),
                forceGguf,
                ModelFormatResolver.isGgufFormat(format),
                ModelFormatResolver.looksLikeGgufPath(modelFile),
                ModelFormatResolver.looksLikeGgufPath(modelPath),
                ModelFormatResolver.looksLikeGgufPath(modelId));
    }

    String[] buildStandaloneGgufStandaloneRunnerArgs() {
        return buildStandaloneGgufStandaloneRunnerArgs(false);
    }

    String[] buildStandaloneGgufStandaloneRunnerArgs(boolean suppressBanner) {
        return GgufStandaloneRunArguments.build(new GgufStandaloneRunArguments.Request(
                suppressBanner,
                isNoBanner(),
                isNoInfo(),
                presentationOptions.raw(),
                presentationOptions.debugPrompt(),
                modelFile,
                modelPath,
                modelId,
                prompt,
                textRunOptions.maxTokens(),
                textRunOptions.temperature(),
                textRunOptions.topK(),
                textRunOptions.topP(),
                engineSelectionOptions,
                parentCommand != null && parentCommand.isUseCpu(),
                parentCommand == null ? null : parentCommand.platform(),
                providerId));
    }
    private boolean hasExplicitGgufEngine() {
        return engineSelectionOptions.javaNative()
                || engineSelectionOptions.llamaCpp()
                || engineSelectionOptions.benchmark()
                || (engineSelectionOptions.engine() != null && !engineSelectionOptions.engine().isBlank());
    }

    private StandaloneRunPolicy.SimpleTextRunOptions standaloneTextRunOptions() {
        return new StandaloneRunPolicy.SimpleTextRunOptions(
                systemPromptOptions,
                textRunOptions,
                conversationSessionOptions,
                toolInvocationOptions,
                retrievalContextOptions,
                visionInputOptions,
                ocrOutputOptions,
                jsonMode,
                enableJsonSse);
    }

    private boolean explicitJavaEngine() {
        return "direct".equals(SafetensorEngineHintPolicy.backendFor(GgufCliEngineOptionResolver.resolve(engineSelectionOptions.benchmark(), engineSelectionOptions.javaNative(), engineSelectionOptions.llamaCpp(), engineSelectionOptions.engine())));
    }

    private boolean explicitLlamaCppEngine() {
        return "gguf".equals(SafetensorEngineHintPolicy.backendFor(GgufCliEngineOptionResolver.resolve(engineSelectionOptions.benchmark(), engineSelectionOptions.javaNative(), engineSelectionOptions.llamaCpp(), engineSelectionOptions.engine())));
    }

    /**
     * Cheap, pre-resolution check for "the user pointed at a safetensors model", used so an
     * explicit {@code --java}/{@code --llamacpp} is not mistaken for a GGUF-only request.
     * An indexed reference counts only if no GGUF entry exists for it (e.g. {@code hf:org/x-GGUF}
     * stays on the GGUF path).
     */
    private boolean requestsSafetensorModel() {
        return SafetensorRunModelSourceResolver.requestsSafetensorModel(
                format,
                modelDir,
                modelFile,
                modelPath,
                modelId,
                ModelFormatResolver::looksLikeGgufPath);
    }




    boolean isProviderActive(String provider) {
        return pluginChecker != null && pluginChecker.hasProvider(provider);
    }

    boolean isRuntimeRouteActive(String runtimeId) {
        if (isProviderActive(runtimeId)) {
            return true;
        }
        if (!"gguf".equalsIgnoreCase(runtimeId)) {
            return false;
        }
        return pluginChecker != null
                && pluginChecker.getRunnerPluginIds().stream()
                .map(id -> id == null ? "" : id.toLowerCase(Locale.ROOT))
                .anyMatch(id -> id.equals("gguf")
                        || id.equals("gguf-runner")
                        || id.contains("gguf"));
    }

    private void printResponse(InferenceResponse response) {
        Map<String, Object> metadata = effectiveExecutionRouteMetadata(response.getMetadata());
        boolean structuredOutput = RunResponseContentRenderer.renderStructured(
                response, metadata, jsonMode,
                ocrOutputOptions.structuredJson(), ocrOutputOptions.jsonOutputPath(), ocrOutputOptions.overlayOutputPath(),
                System.out, System.err);

        if (!structuredOutput) {
            printExecutionRouteInfo(metadata);
            QuantizationCliRenderer.renderQuantCacheInfo(metadata, false).forEach(System.out::println);
            QuantizationCliRenderer.renderKvCacheQuantizationInfo(metadata).forEach(System.out::println);
            System.out.println();
            RunResponseContentRenderer.renderText(response, presentationOptions.raw(), presentationOptions.debugPrompt(), System.out);
        }

        mediaOutputHandler().saveResponseMedia(metadata);

        RunResponseCompletionCoordinator.completeResponse(
                uiRenderer,
                response,
                metadata,
                structuredOutput || isNoInfo() || presentationOptions.onlyText(),
                enableJsonSse || jsonMode,
                isNoBanner());
    }

    private void printExecutionRouteInfo(Map<String, Object> metadata) {
        ExecutionRouteTerminalRenderer.print(metadata, isNoBanner(), System.out::println);
    }

    private Map<String, Object> effectiveExecutionRouteMetadata(Map<String, Object> responseMetadata) {
        return ExecutionRouteMetadata.effective(forcedExecutionRouteMetadata, responseMetadata);
    }

    private MediaOutputCliHandler mediaOutputHandler() {
        return new MediaOutputCliHandler(
                outputPath,
                extension,
                MediaOutputCliHandler::audioDefaultExtension,
                this::maybeWriteAudioMetadataSidecar,
                this::maybeWriteImageMetadataSidecar);
    }

    private void maybeWriteAudioMetadataSidecar(Path audioPath, Map<String, Object> metadata) {
        MediaMetadataSidecarCliHandler.maybeWriteAudioMetadataSidecar(
                MediaMetadataSidecarRequestFactory.audio(
                        audioPath,
                        metadata,
                        mediaMetadataOptions,
                        modelId,
                        providerId,
                        runner,
                        prompt,
                        effectiveTtsVoiceSelector(),
                        audioRunOptions,
                        generationSeedOptions));
    }

    private void maybeWriteImageMetadataSidecar(Path imagePath, Map<String, Object> metadata) {
        MediaMetadataSidecarCliHandler.maybeWriteImageMetadataSidecar(
                MediaMetadataSidecarRequestFactory.image(
                        imagePath,
                        metadata,
                        imageMetadataOptions,
                        modelId,
                        providerId,
                        runner,
                        prompt,
                        imageGenerationOptions,
                        generationSeedOptions));
    }

    private void requestProcessExit() {
        requestProcessExit(0);
    }

    private void requestProcessExit(int status) {
        try {
            Quarkus.asyncExit(status);
        } catch (Throwable ignored) {
        }
        System.exit(status);
    }
}