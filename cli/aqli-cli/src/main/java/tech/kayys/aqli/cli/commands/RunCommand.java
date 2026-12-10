package tech.kayys.aqli.cli.commands;
<<<<<<< HEAD
import tech.kayys.aqli.cli.commands.audio.TtsCliOptionsValidator;
import tech.kayys.aqli.cli.commands.route.RouteReportRunOptions;
import tech.kayys.aqli.cli.commands.pipeline.FeaturePipelineRunOptions;
import tech.kayys.aqli.cli.commands.route.RunnerSelectionRunOptions;
=======
import tech.kayys.aqli.cli.commands.audio.AudioRunStatsRenderer;
import tech.kayys.aqli.cli.commands.audio.AudioMetadataReplayCommandBuilder;
import tech.kayys.aqli.cli.commands.audio.TtsCliOptionsValidator;
import tech.kayys.aqli.cli.commands.route.LiteRtRoutePreflightValidator;
import tech.kayys.aqli.cli.commands.route.RouteReportRunOptions;
import tech.kayys.aqli.cli.commands.pipeline.FeaturePipelineRunOptions;
import tech.kayys.aqli.cli.commands.route.RunnerSelectionRunOptions;
import tech.kayys.aqli.cli.commands.route.SafetensorArtifactPathPolicy;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
import tech.kayys.aqli.cli.commands.route.SafetensorCompatibilityPreflightValidator;
import tech.kayys.aqli.cli.commands.route.ExecutionRouteTerminalRenderer;
import tech.kayys.aqli.cli.commands.route.GgufRouteAliasPolicy;
import tech.kayys.aqli.cli.commands.route.SafetensorEngineHintPolicy;
import tech.kayys.aqli.cli.commands.route.GgufCliEngineOptionResolver;
<<<<<<< HEAD
import tech.kayys.aqli.cli.commands.route.GgufCliBackendOptionResolver;
import tech.kayys.aqli.sdk.route.*;
import tech.kayys.aqli.safetensor.engine.route.*;

=======
import tech.kayys.aqli.cli.commands.audio.TtsCliOptionsValidator.AudioQualityPreset;
import tech.kayys.aqli.sdk.route.*;
import tech.kayys.aqli.safetensor.engine.route.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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
<<<<<<< HEAD
=======
import tech.kayys.aqli.sdk.model.PullProgress;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
import tech.kayys.aqli.sdk.exception.SdkException;
import tech.kayys.aqli.safetensor.engine.generation.DirectInferenceEngine;
import tech.kayys.aqli.spi.inference.InferenceRequest;
import tech.kayys.aqli.spi.inference.InferenceResponse;
<<<<<<< HEAD
import tech.kayys.aqli.cli.commands.request.RunRequestBaseAssembler;
import tech.kayys.aqli.cli.commands.request.RunInferenceRequestAssembler;
import tech.kayys.aqli.cli.commands.request.RuntimeRoutingRunRequestConfiguration;
=======
import tech.kayys.aqli.spi.inference.StreamingInferenceChunk;
import tech.kayys.aqli.cli.commands.request.RunRequestBaseAssembler;
import tech.kayys.aqli.cli.commands.request.RunInferenceRequestAssembler;
import tech.kayys.aqli.cli.commands.request.RuntimeRoutingRunRequestConfiguration;
import tech.kayys.aqli.cli.commands.request.ModelSourceRunRequestParameterMapper;
import tech.kayys.aqli.cli.commands.runtime.RuntimeExecutionRunRequestParameterMapper;
import tech.kayys.aqli.cli.commands.request.RuntimeQuantizationRequestConfiguration;
import tech.kayys.aqli.cli.commands.request.RuntimeProfilingRequestConfiguration;
import tech.kayys.aqli.cli.commands.request.RuntimeResponseCacheRequestConfiguration;
import tech.kayys.aqli.cli.commands.request.RuntimeOutputFormatRequestConfiguration;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732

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
<<<<<<< HEAD
=======
import java.nio.file.Paths;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
<<<<<<< HEAD
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import tech.kayys.aqli.cli.chat.ChatUIRenderer;
import tech.kayys.aqli.cli.chat.OpenAiSseRenderer;
=======
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.UUID;
import java.util.stream.Stream;
import tech.kayys.aqli.cli.chat.ChatUIRenderer;
import tech.kayys.aqli.audio.output.LivePcmAudioPlayer;
import tech.kayys.aqli.audio.output.StreamingAudioOutputSession;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
import tech.kayys.aqli.onnx.runner.tts.moss.cache.MossTtsCacheSettings;
import tech.kayys.aqli.onnx.runner.tts.moss.MossTtsOnnxGraphResolver;
import tech.kayys.aqli.onnx.runner.tts.moss.cache.MossTtsOnnxCacheDiagnostics;
import tech.kayys.aqli.onnx.runner.tts.moss.cache.OptimizedCacheDirectoryScanner;
import tech.kayys.aqli.onnx.runner.tts.moss.cache.OptimizedCachePruner;
import tech.kayys.aqli.onnx.runner.tts.moss.cache.MossTtsOptimizedCacheMaintenance;
<<<<<<< HEAD
import tech.kayys.aqli.cli.commands.audio.AudioMetadataReplayCliHandler;
=======
import tech.kayys.aqli.cli.commands.audio.AudioMetadataReplayParser;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
import tech.kayys.aqli.cli.commands.audio.AudioRunRequestParameterMapper;
import tech.kayys.aqli.cli.commands.audio.AudioRunOptions;
import tech.kayys.aqli.cli.commands.generation.GenerationSeedRunOptions;
import tech.kayys.aqli.cli.commands.audio.AudioReplayRunOptions;
import tech.kayys.aqli.cli.commands.image.ImageRunRequestParameterMapper;
<<<<<<< HEAD
import tech.kayys.aqli.cli.commands.image.ImageGenerationRunOptions;
import tech.kayys.aqli.cli.commands.image.ImageMetadataRunOptions;
import tech.kayys.aqli.cli.commands.image.ImageInputCliHandler;
=======
import tech.kayys.aqli.cli.commands.text.TextRunRequestParameterMapper;
import tech.kayys.aqli.cli.commands.input.PromptInputRunOptions;
import tech.kayys.aqli.cli.commands.audio.AudioReplayOutputPathResolver;
import tech.kayys.aqli.cli.commands.image.ImageGenerationRunOptions;
import tech.kayys.aqli.cli.commands.image.ImageMetadataRunOptions;
import tech.kayys.aqli.cli.commands.image.ImageGenerationRunRequestParameterMapper;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
import tech.kayys.aqli.cli.commands.image.VisionInputRunOptions;
import tech.kayys.aqli.cli.commands.ocr.OcrOutputRunOptions;
import tech.kayys.aqli.cli.commands.tts.TtsOperationsRunOptions;
import tech.kayys.aqli.cli.commands.tts.TtsVoiceDiscoveryRunOptions;
import tech.kayys.aqli.cli.commands.plugin.ExternalPluginLoadingRunOptions;
<<<<<<< HEAD
import tech.kayys.aqli.cli.commands.plugin.PromptlessExtensionModelPolicy;
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
import tech.kayys.aqli.cli.commands.retrieval.RetrievalContextRunOptions;
import tech.kayys.aqli.cli.commands.tools.ToolInvocationRunOptions;
import tech.kayys.aqli.cli.commands.session.ConversationSessionRunOptions;
import tech.kayys.aqli.cli.commands.conversation.SystemPromptRunOptions;
import tech.kayys.aqli.cli.commands.model.FallbackModelRunOptions;
import tech.kayys.aqli.cli.commands.model.ModelRepositoryRunOptions;
import tech.kayys.aqli.cli.commands.model.ModelSourceRunOptions;
<<<<<<< HEAD
import tech.kayys.aqli.cli.commands.model.ModelConversionRunOptions;
import tech.kayys.aqli.cli.commands.model.ModelRoutingRunOptions;
import tech.kayys.aqli.cli.commands.runtime.QuantizationCliRenderer;
=======
import tech.kayys.aqli.cli.commands.model.ModelSelectionRunOptions;
import tech.kayys.aqli.cli.commands.model.ModelConversionRunOptions;
import tech.kayys.aqli.cli.commands.model.ModelRoutingRunOptions;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
import tech.kayys.aqli.cli.commands.runtime.QuantizationRunOptions;
import tech.kayys.aqli.cli.commands.runtime.RuntimeProfileRunOptions;
import tech.kayys.aqli.cli.commands.media.MediaMetadataRunOptions;
import tech.kayys.aqli.cli.commands.media.MediaOutputRunOptions;
import tech.kayys.aqli.cli.commands.presentation.RunPresentationRunOptions;
<<<<<<< HEAD
import tech.kayys.aqli.cli.commands.diagnostics.OnnxDiagnosticsRunOptions;
import tech.kayys.aqli.cli.commands.onnx.OnnxModelVariantRunOptions;
import tech.kayys.aqli.cli.commands.replay.ReplayShellCommandFormatter;
import tech.kayys.aqli.cli.runtime.RunPlatformPreflightCliHandler;
=======
import tech.kayys.aqli.cli.commands.response.ResponseDeliveryRunOptions;
import tech.kayys.aqli.cli.commands.diagnostics.OnnxDiagnosticsRunOptions;
import tech.kayys.aqli.cli.commands.onnx.OnnxModelVariantRunOptions;
import tech.kayys.aqli.cli.commands.replay.ReplayShellCommandFormatter;
import tech.kayys.aqli.cli.commands.run.stream.RunStreamExecutionCoordinator;
import tech.kayys.aqli.cli.commands.run.stream.RunStreamMetrics;
import tech.kayys.aqli.cli.commands.run.routing.RunModelPathPolicy;
import tech.kayys.aqli.cli.runtime.CliMetalRuntime;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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
<<<<<<< HEAD
=======
    private PromptInputRunOptions promptInputOptions;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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
<<<<<<< HEAD

    @Option(names = { "-m", "--model" }, description = "Model ID for repository resolution (e.g., huggingface ID)")
=======
    private ResponseDeliveryRunOptions responseDeliveryOptions;
    private ModelSelectionRunOptions modelSelectionOptions;

>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    public String modelId;

    public String modelFile;

    public String modelDir;

<<<<<<< HEAD
    @Option(names = { "-p", "--prompt" }, description = "Input prompt")
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    public String prompt;

    String providerId;

    String runner;

<<<<<<< HEAD
    @Option(names = { "-s", "--stream" }, description = "Stream output", defaultValue = "true")
    boolean stream;

    @Option(names = { "--json" }, description = "Enable JSON output mode", defaultValue = "false")
    boolean jsonMode;

    @Option(names = {
            "--enable-json" }, description = "Emit OpenAI-compatible SSE JSON for streamed chunks", defaultValue = "false")
    boolean enableJsonSse;

=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    String modelPath;

    String convertMode;

    String ggufOutType;

    String format;

    boolean direct;

    String ggufQuant;

<<<<<<< HEAD
    @Option(names = { "--gguf" }, description = "Force GGUF conversion and usage", defaultValue = "false")
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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
<<<<<<< HEAD
        picocli.CommandLine.ParseResult parseResult = commandSpec.commandLine().getParseResult();
        runtimeProfileOptions = runCapabilityRegistry.requiredSnapshot(
                "runtime-profile", parseResult, RuntimeProfileRunOptions.class);
        runtimeProfile = runtimeProfileOptions.enabled();

        quantizationOptions = runCapabilityRegistry.requiredSnapshot(
                "quantization", parseResult, QuantizationRunOptions.class);
=======
        RunCommandCapabilityOptionsReader options = new RunCommandCapabilityOptionsReader(
                runCapabilityRegistry, commandSpec.commandLine().getParseResult());
        runtimeProfileOptions = options.require(
                "runtime-profile",
                RuntimeProfileRunOptions.class,
                "The runtime-profile run capability is not registered or does not provide RuntimeProfileRunOptions");
        runtimeProfile = runtimeProfileOptions.enabled();

        quantizationOptions = options.require(
                "quantization",
                QuantizationRunOptions.class,
                "The quantization run capability is not registered or does not provide QuantizationRunOptions");
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
        quantizeStrategy = quantizationOptions.strategy();
        quantizeBits = quantizationOptions.bits();
        quantizeKv = quantizationOptions.kvCacheMode();

<<<<<<< HEAD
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
=======
        textRunOptions = options.require(
                "text",
                tech.kayys.aqli.cli.commands.text.TextRunOptions.class,
                "The 'text' run capability is not registered or does not provide TextRunOptions");

        featurePipelineOptions = options.require(
                "feature-pipeline",
                FeaturePipelineRunOptions.class,
                "The 'feature-pipeline' run capability is not registered or does not provide FeaturePipelineRunOptions");

        generationSeedOptions = options.require(
                "generation-seed",
                GenerationSeedRunOptions.class,
                "The 'generation-seed' run capability is not registered or does not provide GenerationSeedRunOptions");

        responseCacheOptions = options.require(
                "response-cache",
                tech.kayys.aqli.cli.commands.request.ResponseCacheRunOptions.class,
                "The 'response-cache' run capability is not registered or does not provide ResponseCacheRunOptions");

        audioRunOptions = options.require(
                "audio",
                AudioRunOptions.class,
                "The 'audio' run capability is not registered or does not provide AudioRunOptions");

        audioReplayOptions = options.require(
                "audio-replay",
                AudioReplayRunOptions.class,
                "The 'audio-replay' run capability is not registered or does not provide AudioReplayRunOptions");

        imageGenerationOptions = options.require(
                "image-generation",
                ImageGenerationRunOptions.class,
                "The 'image-generation' run capability is not registered or does not provide ImageGenerationRunOptions");

        visionInputOptions = options.require(
                "vision-input",
                VisionInputRunOptions.class,
                "The 'vision-input' run capability is not registered or does not provide VisionInputRunOptions");

        ocrOutputOptions = options.require(
                "ocr-output",
                OcrOutputRunOptions.class,
                "The 'ocr-output' run capability is not registered or does not provide OcrOutputRunOptions");

        ttsOperationsOptions = options.require(
                "tts-operations",
                TtsOperationsRunOptions.class,
                "The 'tts-operations' run capability is not registered or does not provide TtsOperationsRunOptions");

        ttsVoiceDiscoveryOptions = options.require(
                "tts-voice-discovery",
                TtsVoiceDiscoveryRunOptions.class,
                "The 'tts-voice-discovery' run capability is not registered or does not provide TtsVoiceDiscoveryRunOptions");

        externalPluginLoadingOptions = options.require(
                "external-plugin-loading",
                ExternalPluginLoadingRunOptions.class,
                "The 'external-plugin-loading' run capability is not registered or does not provide ExternalPluginLoadingRunOptions");

        retrievalContextOptions = options.require(
                "retrieval-context",
                RetrievalContextRunOptions.class,
                "The 'retrieval-context' run capability is not registered or does not provide RetrievalContextRunOptions");

        fallbackModelOptions = options.require(
                "model-fallback",
                FallbackModelRunOptions.class,
                "The model-fallback run capability is not registered or does not provide FallbackModelRunOptions");

        modelSourceOptions = options.require(
                "model-source",
                ModelSourceRunOptions.class,
                "The 'model-source' run capability is not registered or does not provide ModelSourceRunOptions");
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
        modelFile = modelSourceOptions.modelFile();
        modelDir = modelSourceOptions.modelDirectory();
        modelPath = modelSourceOptions.modelPath();

<<<<<<< HEAD
        modelRepositoryOptions = runCapabilityRegistry.requiredSnapshot(
                "model-repository", parseResult, ModelRepositoryRunOptions.class);
=======
        modelRepositoryOptions = options.require(
                "model-repository",
                ModelRepositoryRunOptions.class,
                "The 'model-repository' run capability is not registered or does not provide ModelRepositoryRunOptions");
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732

        if (modelRepositoryOptions.force() && modelRepositoryOptions.offline()) {
            throw new picocli.CommandLine.ParameterException(
                    commandSpec.commandLine(),
                    "--force cannot be combined with --offline/--local");
        }

<<<<<<< HEAD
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
=======
        modelRoutingOptions = options.require(
                "model-routing",
                ModelRoutingRunOptions.class,
                "The 'model-routing' run capability is not registered or does not provide ModelRoutingRunOptions");
        providerId = modelRoutingOptions.providerId();
        format = modelRoutingOptions.format();

        modelConversionOptions = options.require(
                "model-conversion",
                ModelConversionRunOptions.class,
                "The 'model-conversion' run capability is not registered or does not provide ModelConversionRunOptions");
        convertMode = modelConversionOptions.convertMode();
        ggufOutType = modelConversionOptions.ggufOutType();
        ggufQuant = modelConversionOptions.ggufQuant();
        forceGguf = modelConversionOptions.forceGguf();

        systemPromptOptions = options.require(
                "system-prompt",
                SystemPromptRunOptions.class,
                "The 'system-prompt' run capability is not registered or does not provide SystemPromptRunOptions");

        conversationSessionOptions = options.require(
                "conversation-session",
                ConversationSessionRunOptions.class,
                "The 'conversation-session' run capability is not registered or does not provide ConversationSessionRunOptions");

        toolInvocationOptions = options.require(
                "tool-invocation",
                ToolInvocationRunOptions.class,
                "The 'tool-invocation' run capability is not registered or does not provide ToolInvocationRunOptions");

        onnxModelVariantOptions = options.require(
                "onnx-model-variant",
                OnnxModelVariantRunOptions.class,
                "The 'onnx-model-variant' run capability is not registered or does not provide OnnxModelVariantRunOptions");

        onnxDiagnosticsOptions = options.require(
                "onnx-diagnostics",
                OnnxDiagnosticsRunOptions.class,
                "The 'onnx-diagnostics' run capability is not registered or does not provide OnnxDiagnosticsRunOptions");

        mediaMetadataOptions = options.require(
                "media-metadata",
                MediaMetadataRunOptions.class,
                "The 'media-metadata' run capability is not registered or does not provide MediaMetadataRunOptions");

        imageMetadataOptions = options.require(
                "image-metadata",
                ImageMetadataRunOptions.class,
                "The 'image-metadata' run capability is not registered or does not provide ImageMetadataRunOptions");

        mediaOutputOptions = options.require(
                "media-output",
                MediaOutputRunOptions.class,
                "The 'media-output' run capability is not registered or does not provide MediaOutputRunOptions");
        outputPath = mediaOutputOptions.outputPath();
        extension = mediaOutputOptions.extension();

        routeReportOptions = options.require(
                "route-report",
                RouteReportRunOptions.class,
                "The 'route-report' run capability is not registered or does not provide RouteReportRunOptions");

        runnerSelectionOptions = options.require(
                "runner-selection",
                RunnerSelectionRunOptions.class,
                "The 'runner-selection' run capability is not registered or does not provide RunnerSelectionRunOptions");
        runner = runnerSelectionOptions.runner();

        engineSelectionOptions = options.require(
                "engine-selection",
                tech.kayys.aqli.cli.commands.engine.EngineSelectionRunOptions.class,
                "The 'engine-selection' run capability is not registered or does not provide EngineSelectionRunOptions");
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
        preferAlternateRuntime = engineSelectionOptions.preferAlternateRuntime();
        direct = engineSelectionOptions.directSafetensor();
        pluginId = engineSelectionOptions.pluginId();

<<<<<<< HEAD
        presentationOptions = runCapabilityRegistry.requiredSnapshot(
                "run-presentation", parseResult, RunPresentationRunOptions.class);
=======
        presentationOptions = options.require(
                "run-presentation",
                RunPresentationRunOptions.class,
                "The 'run-presentation' run capability is not registered or does not provide RunPresentationRunOptions");

        responseDeliveryOptions = options.require(
                "response-delivery",
                ResponseDeliveryRunOptions.class,
                "The 'response-delivery' run capability is not registered or does not provide ResponseDeliveryRunOptions");
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732

        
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
<<<<<<< HEAD
            var sidecarOperationExitCode =
                    RunMediaSidecarCliHandler.runRequestedOperation(
                            mediaMetadataOptions, imageMetadataOptions, outputPath);
            if (sidecarOperationExitCode.isPresent()) {
                requestProcessExit(sidecarOperationExitCode.getAsInt());
=======
            if (mediaMetadataOptions.audioRefreshPath() != null && !mediaMetadataOptions.audioRefreshPath().isBlank()) {
                requestProcessExit(refreshAudioMetadataSidecar() ? 0 : 1);
                return;
            }
            if (mediaMetadataOptions.audioVerifyPath() != null && !mediaMetadataOptions.audioVerifyPath().isBlank()) {
                requestProcessExit(verifyAudioMetadataSidecar() ? 0 : 1);
                return;
            }
            if (imageMetadataOptions.imageRefreshPath() != null && !imageMetadataOptions.imageRefreshPath().isBlank()) {
                requestProcessExit(refreshImageMetadataSidecar() ? 0 : 1);
                return;
            }
            if (imageMetadataOptions.imageVerifyPath() != null && !imageMetadataOptions.imageVerifyPath().isBlank()) {
                requestProcessExit(verifyImageMetadataSidecar() ? 0 : 1);
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
                return;
            }
            if (!loadAudioMetadataReplayIfRequested()) {
                requestProcessExit(1);
                return;
            }
<<<<<<< HEAD
            if (!TtsCliOptionsValidator.validateAudioOptions(audioRunOptions)) {
=======
            if (!validateTtsAudioCliOptions()) {
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
                requestProcessExit(1);
                return;
            }

<<<<<<< HEAD
            providerId = ModelFormatResolver.normalizeProvider(providerId);
=======
            providerId = normalizeRequestedProvider(providerId);
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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

<<<<<<< HEAD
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
=======
            if (!routeReportOptions.enabled() && tryCachedGemma4MobileQatLiteRtRun(requestedProviderExplicit, requestedProviderId)) {
                return;
            }

            if (!routeReportOptions.enabled() && explicitLlamaCppEngine() && !prepareLlamaCppFromLocalSafetensor()) {
                requestProcessExit(1);
                return;
            }

            if (!routeReportOptions.enabled() && tryStandaloneGgufRun()) {
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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
<<<<<<< HEAD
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

=======
            if (!routeReportOptions.enabled() && CliMetalRuntime.isMetal(detectedPlatform)) {
                ensureMetalRuntimeInitialized();
            }

            if (!routeReportOptions.enabled() && parentCommand != null && parentCommand.verbose) {
                System.out.println(ChatUIRenderer.CYAN + "Platform: " + detectedPlatform.getDisplayName() + ChatUIRenderer.RESET);
                if (detectedPlatform.isCpu()) {
                    System.out.println(ChatUIRenderer.YELLOW + "⚠️  Running on CPU (GPU acceleration not available)" + ChatUIRenderer.RESET);
                } else {
                    boolean isMetalPlatform = CliMetalRuntime.isMetal(detectedPlatform);
                    if (isMetalPlatform && !isMetalNativeRuntimeActive()) {
                        System.out.println(ChatUIRenderer.YELLOW
                                + "⚠️  Metal selected but native runtime is not active (CPU fallback likely)"
                                + ChatUIRenderer.RESET);
                    } else {
                        System.out.println(ChatUIRenderer.GREEN + "✓ GPU acceleration enabled" + ChatUIRenderer.RESET);
                    }
                }
                printMetalRuntimeStatus();
                System.out.println();
            }

            boolean isMetalPlatform = CliMetalRuntime.isMetal(detectedPlatform);
            if (!routeReportOptions.enabled()
                    && isMetalPlatform
                    && !isMetalNativeRuntimeActive()
                    && !allowCpuFallbackWhenMetalRequested()) {
                System.err.println("Error: Metal platform selected but native Metal runtime is not active.");
                System.err.println("Refusing CPU fallback for this run so performance behavior stays explicit.");
                System.err.println("Set AQLI_ALLOW_CPU_FALLBACK=true to override.");
                System.exit(1);
                return;
            }

            long startTime = System.currentTimeMillis();

>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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
<<<<<<< HEAD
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
=======
            uiRenderer.setJsonMode(responseDeliveryOptions.openAiSse() || responseDeliveryOptions.jsonOutput() || ttsVoiceDiscoveryOptions.listVoicesJson() || ocrOutputOptions.structuredJson() || routeReportOptions.enabled());
            if (!quietRouteResolutionOutput()) {
                uiRenderer.printBanner();
            }

            if (isMcpProvider()) {
                if (!quietRouteResolutionOutput()) {
                    System.out.println("MCP provider selected; skipping local model lookup.");
                }
            } else {
                ExplicitModelInputResolver.Result explicitModelInput =
                        ExplicitModelInputResolver.resolve(
                                new ExplicitModelInputResolver.Options(
                                        modelFile,
                                        modelDir,
                                        modelPath,
                                        modelRepositoryOptions.importModel(),
                                        modelRepositoryOptions.copyModel(),
                                        providerExplicit,
                                        providerId,
                                        format),
                                sdk);
                if (!explicitModelInput.successful()) {
                    System.err.println(explicitModelInput.error());
                    return;
                }
                if (explicitModelInput.resolved()) {
                    modelId = explicitModelInput.modelId();
                    finalLocalPath = explicitModelInput.localPath();
                    customModelPathUsed = true;
                    providerId = explicitModelInput.providerId();
                    format = explicitModelInput.format();
                    if (!quietRouteResolutionOutput()) {
                        explicitModelInput.messages().forEach(System.out::println);
                    }
                }
            }

            if (!customModelPathUsed && modelId != null && !modelId.isBlank()) {
                LocalModelIndexInputResolver.Result indexedModel =
                        LocalModelIndexInputResolver.resolve(
                                new LocalModelIndexInputResolver.Options(
                                        modelId,
                                        format,
                                        providerId,
                                        providerExplicit,
                                        quietRouteResolutionOutput(),
                                        responseDeliveryOptions.jsonOutput(),
                                        ocrOutputOptions.structuredJson()),
                                LocalModelIndexMetadataInference::providerFor,
                                LocalModelIndexMetadataInference::formatFor);
                if (indexedModel.disabled()) {
                    indexedModel.messages().forEach(System.err::println);
                    return;
                }
                if (indexedModel.resolved()) {
                    modelId = indexedModel.modelId();
                    finalLocalPath = indexedModel.localPath();
                    customModelPathUsed = true;
                    providerId = indexedModel.providerId();
                    format = indexedModel.format();
                    indexedModel.messages().forEach(System.out::println);
                }
            }

            boolean routeReportRepositoryResolutionSkipped = false;
            if (!customModelPathUsed && (modelFile == null || modelFile.isBlank())
                    && (modelDir == null || modelDir.isBlank())
                    && (modelPath == null || modelPath.isEmpty())) {
                if (!shouldAllowRepositoryResolutionDuringRouteReport()) {
                    routeReportRepositoryResolutionSkipped = true;
                } else {                    String preparationProviderId = providerId;                    RunModelPreparationResolver.Result preparation =
                            RunModelPreparationResolver.resolve(
                                    new RunModelPreparationResolver.Options(
                                            modelId, requestedModelRef, format, providerId, pluginId,
                                            ggufQuant, ggufOutType, forceGguf, modelRepositoryOptions.force(), providerExplicit,
                                            quietRouteResolutionOutput(), fallbackModelOptions.modelIds()),
                                    sdk,
                                    this::resolveModelPreparationRepositoryFallback,
                                    LocalModelIndexMetadataInference::providerFor,
                                    LocalModelIndexMetadataInference::formatFor,
                                    path -> SafetensorCompatibilityPreflightValidator.detect(preparationProviderId, path),
                                    (reference, selectedProvider) ->
                                            ModelSourceRoutingPolicy.requiresLocalHfRepositoryResolution(
                                                    reference, selectedProvider, isMcpProvider()),
                                    new tech.kayys.aqli.cli.commands.progress.ModelPreparationProgressRenderer(
                                            quietRouteResolutionOutput(), System.out));
                    if (!quietRouteResolutionOutput()) {
                        System.out.println();
                        preparation.notices().forEach(System.out::println);
                    }
                    if (preparation.error() != null) {
                        System.err.println("\nError: " + preparation.error());
                        return;
                    }
                    if (preparation.stopExecution()) {
                        return;
                    }
                    modelId = preparation.modelId();
                    finalLocalPath = preparation.localPath();
                    customModelPathUsed = preparation.customModelPathUsed();
                    providerId = preparation.providerId();
                    format = preparation.format();
                }
            }
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732

            if (!quietRouteResolutionOutput()) {
                tech.kayys.aqli.cli.util.QuantSuggestionDetector.suggestIfNeeded(
                        modelId, finalLocalPath, quantizeStrategy, false);
            }

<<<<<<< HEAD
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
=======
            ProviderLocalPathResolver.Result providerLocalPathResolution =
                    ProviderLocalPathResolver.resolve(
                            sdk,
                            providerId,
                            modelId,
                            finalLocalPath,
                            SafetensorArtifactPathPolicy::isSafetensorCheckpointDir,
                            SafetensorArtifactPathPolicy::isSafetensorWeightFile,
                            System.out::println,
                            System.err::println);
            if (!providerLocalPathResolution.ok()) {
                return;
            }
            finalLocalPath = providerLocalPathResolution.localPath();
            CliLocalModelResolver localModelResolver = new CliLocalModelResolver();
            AlternateRuntimeSelectionCoordinator.Result alternateRuntimeSelection =
                    AlternateRuntimeSelectionCoordinator.select(
                            new AlternateRuntimeSelectionCoordinator.Options(
                                    providerId, modelId, finalLocalPath, format,
                                    providerExplicit, preferAlternateRuntime, runnerRouteReport),
                            localModelResolver,
                            this::isProviderActive,
                            this::isRuntimeRouteActive);
            if (!quietRouteResolutionOutput()) {
                alternateRuntimeSelection.notices().forEach(System.out::println);
            }
            providerId = alternateRuntimeSelection.providerId();
            modelId = alternateRuntimeSelection.modelId();
            finalLocalPath = alternateRuntimeSelection.localPath();
            format = alternateRuntimeSelection.format();
            runnerRouteReport = alternateRuntimeSelection.routeReport();
            DirectSafetensorRoutePolicy.RouteValidation gemma3RouteValidation =
                    RunRouteValidationCoordinator.validateExecutionRoute(providerId, modelId, finalLocalPath);
            if (!gemma3RouteValidation.allowed()) {
                gemma3RouteValidation.messages().forEach(System.err::println);
                return;
            }

            List<String> normalizedInputImages = normalizedInputImagePaths();
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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
<<<<<<< HEAD
                                DirectSafetensorRunCliPolicy.effectiveDirect(
                                        direct, explicitJavaEngine(), finalLocalPath),
=======
                                effectiveDirect(finalLocalPath),
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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
<<<<<<< HEAD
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
=======
                requestProcessExit(printTtsVoices(modelId, finalLocalPath));
                return;
            }

            if (ttsOperationsOptions.diagnostics()) {
                requestProcessExit(printTtsDiagnostics(modelId, finalLocalPath));
                return;
            }

            if (ttsOperationsOptions.warmup()) {
                if (!ensureMossTtsCodecAvailableIfNeeded(modelId, finalLocalPath)) {
                    requestProcessExit(1);
                    return;
                }
                requestProcessExit(warmupMossTts(modelId, finalLocalPath));
                return;
            }

            if (ttsOperationsOptions.cachePrune() || ttsOperationsOptions.cachePruneApply()) {
                if (!ensureMossTtsCodecAvailableIfNeeded(modelId, finalLocalPath)) {
                    requestProcessExit(1);
                    return;
                }
                requestProcessExit(pruneMossTtsOptimizedCache(modelId, finalLocalPath));
                return;
            }

            if (onnxDiagnosticsOptions.diagnostics()) {
                int diagnosticsExitCode =
                        printOnnxDiagnostics(requestedModelRef != null ? requestedModelRef : modelId, finalLocalPath);
                if (onnxDiagnosticsOptions.visionProbe() || onnxDiagnosticsOptions.pipelineProbe()) {
                    diagnosticsExitCode = Math.max(diagnosticsExitCode,
                            printOnnxVisionProbe(
                                    requestedModelRef != null ? requestedModelRef : modelId,
                                    finalLocalPath,
                                    onnxDiagnosticsOptions.pipelineProbe()));
                }
                requestProcessExit(diagnosticsExitCode);
                return;
            }

            if (onnxDiagnosticsOptions.visionProbe() || onnxDiagnosticsOptions.pipelineProbe()) {
                requestProcessExit(printOnnxVisionProbe(
                        requestedModelRef != null ? requestedModelRef : modelId,
                        finalLocalPath,
                        onnxDiagnosticsOptions.pipelineProbe()));
                return;
            }

            if (!validateInputImages(normalizedInputImages)) {
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
                requestProcessExit(1);
                return;
            }
            if ((visionInputOptions.ocrMode() || !normalizedInputImages.isEmpty()) && (prompt == null || prompt.isBlank())) {
                prompt = "Extract all text from the image.";
            }
            boolean structuredOcrOutput =
<<<<<<< HEAD
                    (jsonMode
=======
                    (responseDeliveryOptions.jsonOutput()
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
                            || ocrOutputOptions.structuredJson()
                            || (ocrOutputOptions.jsonOutputPath() != null && !ocrOutputOptions.jsonOutputPath().isBlank())
                            || (ocrOutputOptions.overlayOutputPath() != null && !ocrOutputOptions.overlayOutputPath().isBlank()))
                            && (visionInputOptions.ocrMode() || !normalizedInputImages.isEmpty());
<<<<<<< HEAD
            boolean effectiveStream = stream && !structuredOcrOutput;

            boolean promptlessExtensionRun =
                    PromptlessExtensionModelPolicy.allowsPromptlessRun(modelId, finalLocalPath);
=======
            boolean effectiveStream = responseDeliveryOptions.streaming() && !structuredOcrOutput;

            boolean promptlessExtensionRun = allowsPromptlessExtensionRun(modelId, finalLocalPath);
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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

<<<<<<< HEAD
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
=======
            if (tryStandaloneLiteRtRun(finalLocalPath)) {
                return;
            }

            if (tryStandaloneGgufRun(true)) {
                return;
            }

            if (!ensureMossTtsCodecAvailableIfNeeded(modelId, finalLocalPath)) {
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
                requestProcessExit(1);
                return;
            }

<<<<<<< HEAD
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
=======
            String executionProviderId = routeExecutionProviderId(providerId, finalLocalPath);
            RunnerRouteReport effectiveRunnerRouteReport =
                    runnerRouteReport.withEffectiveRoute(executionProviderId, format);
            forcedExecutionRouteMetadata = effectiveRunnerRouteReport.toMetadata();

            if (effectiveDirect(finalLocalPath)) {
                providerId = "safetensor";
                
                executionProviderId = "safetensor";
                effectiveRunnerRouteReport = effectiveRunnerRouteReport.withEffectiveRoute(executionProviderId, format);
                forcedExecutionRouteMetadata = effectiveRunnerRouteReport.toMetadata();
            } else if (executionProviderId != null && !executionProviderId.isEmpty()) {
                
            }
            effectiveRunnerRouteReport = RouteBenchmarkProfileCoordinator.applyCachedProfile(
                    effectiveRunnerRouteReport,
                    requestedModelRef,
                    modelId,
                    finalLocalPath);
            forcedExecutionRouteMetadata = effectiveRunnerRouteReport.toMetadata();

            String litertPreflightFailure = LiteRtRoutePreflightValidator.detectUnsupported(executionProviderId, finalLocalPath);
            if (litertPreflightFailure != null) {
                if (!responseDeliveryOptions.openAiSse()) {
                    uiRenderer.printModelInfo(modelId, providerId, format, null, false);
                    printQuantizationInfo();
                }
                System.err.println(litertPreflightFailure);
                requestProcessExit();
                return;
            }

            DirectSafetensorRoutePolicy.RouteValidation gemma4UnifiedMultimodalRouteValidation =
                    DirectSafetensorRoutePolicy.validateGemma4UnifiedMultimodalExecutionRoute(
                            executionProviderId,
                            modelId,
                            finalLocalPath,
                            !normalizedInputImages.isEmpty(),
                            visionInputOptions.ocrMode());
            if (!gemma4UnifiedMultimodalRouteValidation.allowed()) {
                if (!responseDeliveryOptions.openAiSse()) {
                    uiRenderer.printModelInfo(modelId, providerId, format, null, false);
                    printQuantizationInfo();
                }
                gemma4UnifiedMultimodalRouteValidation.messages().forEach(System.err::println);
                requestProcessExit(1);
                return;
            }

            DirectSafetensorRoutePolicy.RouteValidation gemma4UnifiedRouteValidation =
                    DirectSafetensorRoutePolicy.validateGemma4UnifiedExecutionRoute(
                            executionProviderId, modelId, finalLocalPath);
            if (!gemma4UnifiedRouteValidation.allowed()) {
                if (!responseDeliveryOptions.openAiSse()) {
                    uiRenderer.printModelInfo(modelId, providerId, format, null, false);
                    printQuantizationInfo();
                }
                gemma4UnifiedRouteValidation.messages().forEach(System.err::println);
                requestProcessExit(1);
                return;
            }
            printCompatibilityHintBeforeInference();

            String requestModelTarget = RunModelPathPolicy.shouldUseLocalModelPath(executionProviderId, finalLocalPath)
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
                    ? finalLocalPath
                    : modelId;
            List<tech.kayys.aqli.spi.tool.ToolDefinition> requestedTools =
                    ToolRunRequestConfiguration.loadTools(toolInvocationOptions.toolFiles(), toolInvocationOptions.mcpTools());
            Object requestedToolChoice = ToolRunRequestConfiguration.parseToolChoice(toolInvocationOptions.toolChoice());
            RagRunRequestConfiguration.RagContext ragContext =
                    RagRunRequestConfiguration.load(retrievalContextOptions.contexts(), retrievalContextOptions.files(), retrievalContextOptions.maxChars(), prompt);

<<<<<<< HEAD
            boolean libtorchSafetensorCliBridge = "libtorch".equalsIgnoreCase(providerId)
                    && "safetensor".equalsIgnoreCase(executionProviderId);
            String ggufEngineHint = GgufCliEngineOptionResolver.resolve(engineSelectionOptions.benchmark(), engineSelectionOptions.javaNative(), engineSelectionOptions.llamaCpp(), engineSelectionOptions.engine());
=======
            InferenceRequest.Builder requestBuilder = RunInferenceRequestFactory.createBase(
                    new RunInferenceRequestFactory.Options(
                            requestModelTarget,
                            prompt,
                            textRunOptions.temperature(),
                            textRunOptions.topP(),
                            textRunOptions.topK(),
                            textRunOptions.repeatPenalty(),
                            responseDeliveryOptions.jsonOutput(),
                            textRunOptions.maxTokens(),
                            pluginId,
                            effectiveStream,
                            conversationSessionOptions.sessionId(),
                            textRunOptions.mirostat(),
                            textRunOptions.grammar(),
                            responseCacheOptions.bypassCache()));

            ModelSourceRunRequestParameterMapper.apply(
                    requestBuilder,
                    new ModelSourceRunRequestParameterMapper.Options(
                            customModelPathUsed,
                            finalLocalPath,
                            requestedModelRef));
            TextRunRequestParameterMapper.apply(requestBuilder, textRunOptions);

            RuntimeExecutionRunRequestParameterMapper.apply(
                    requestBuilder,
                    new RuntimeExecutionRunRequestParameterMapper.Options(
                            quantizeStrategy,
                            quantizeBits,
                            quantizeKv,
                            runtimeProfile));
            RuntimeQuantizationRequestConfiguration.apply(
                    requestBuilder,
                    quantizeStrategy,
                    quantizeBits,
                    quantizeKv);
            RuntimeProfilingRequestConfiguration.apply(requestBuilder, runtimeProfile);

            boolean libtorchSafetensorCliBridge = "libtorch".equalsIgnoreCase(providerId)
                    && "safetensor".equalsIgnoreCase(executionProviderId);
            String ggufEngineHint = GgufCliEngineOptionResolver.resolve(engineSelectionOptions.benchmark(), engineSelectionOptions.javaNative(), engineSelectionOptions.llamaCpp(), engineSelectionOptions.engine());
            RuntimeRoutingRunRequestConfiguration.apply(
                    requestBuilder,
                    new RuntimeRoutingRunRequestConfiguration.Options(
                            effectiveRunnerRouteReport.toMetadata(),
                            runner != null && !runner.isBlank(),
                            effectiveRunnerRouteReport.normalizedRunner(),
                            ggufEngineHint,
                            null,
                            executionProviderId,
                            libtorchSafetensorCliBridge));
            ImageGenerationRunRequestParameterMapper.apply(
                    requestBuilder,
                    new ImageGenerationRunRequestParameterMapper.Options(
                            featurePipelineOptions.pipelineId(),
                            imageGenerationOptions.guidanceScale() == null
                                    ? null
                                    : imageGenerationOptions.guidanceScale().doubleValue(),
                            outputPath,
                            imageGenerationOptions.width(),
                            imageGenerationOptions.height()));
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
            String effectiveOnnxVariant = onnxModelVariantOptions.variant() == null || onnxModelVariantOptions.variant().isBlank()
                    ? null
                    : PaddleOcrVlOnnxPlanner.normalizeVariant(onnxModelVariantOptions.variant());
            String effectiveTtsVoice = effectiveTtsVoiceSelector();
            String effectiveTtsCodec = audioRunOptions.codec() == null || audioRunOptions.codec().isBlank()
                    ? null
<<<<<<< HEAD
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
=======
                    : resolveTtsCodecReference(audioRunOptions.codec());
            AudioQualityPreset audioPreset = audioQualityPreset();
            String effectiveAudioFormat = effectiveAudioFormat(audioPreset);
            Integer effectiveAudioBitrateKbps = effectiveAudioBitrateKbps(audioPreset, effectiveAudioFormat);
            Integer effectiveFlacCompression = effectiveFlacCompression(audioPreset, effectiveAudioFormat);
            AudioRunRequestParameterMapper.apply(requestBuilder, new AudioRunRequestParameterMapper.Options(
                    effectiveTtsVoice,
                    effectiveTtsCodec,
                    audioRunOptions.maxFrames(),
                    audioRunOptions.maxSeconds(),
                    audioRunOptions.quality(),
                    effectiveAudioFormat,
                    effectiveAudioBitrateKbps,
                    audioRunOptions.channels(),
                    audioRunOptions.codecDecode(),
                    audioRunOptions.randomSeed(),
                    audioRunOptions.disablePolish(),
                    audioRunOptions.disableNormalize(),
                    audioRunOptions.gainDb(),
                    audioRunOptions.peakDb(),
                    audioRunOptions.fadeMs(),
                    audioRunOptions.trimSilence(),
                    audioRunOptions.trimDbfs(),
                    audioRunOptions.trimPaddingMs(),
                    audioRunOptions.streamChunkKb(),
                    audioRunOptions.streamProgressFrames(),
                    audioRunOptions.disableStreamProgress(),
                    audioRunOptions.streamPcm(),
                    audioRunOptions.liveAudio(),
                    audioRunOptions.disableLowLatency(),
                    effectiveFlacCompression));

            RuntimeOutputFormatRequestConfiguration.apply(requestBuilder, extension);

            ToolRunRequestConfiguration.apply(requestBuilder, requestedTools, requestedToolChoice);
            RagRunRequestConfiguration.apply(requestBuilder, ragContext, retrievalContextOptions.embeddingModel());

            boolean directSafetensorEligible = shouldUseDirectSafetensorRunPath(providerId, finalLocalPath);
            boolean directSafetensorSdkRoute = directSafetensorEligible && !effectiveStream;
            String effectiveSystemPrompt = effectiveRunSystemPrompt(executionProviderId, finalLocalPath);
            if (directSafetensorSdkRoute) {
                DirectSafetensorRunProfile directProfile =
                        directSafetensorRunProfile(executionProviderId, finalLocalPath);
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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
<<<<<<< HEAD
                            AudioRunRequestParameterMapper.fromRunOptions(
                                    audioRunOptions, effectiveTtsVoice, effectiveTtsCodec),
=======
                            new AudioRunRequestParameterMapper.Options(
                                    effectiveTtsVoice,
                                    effectiveTtsCodec,
                                    audioRunOptions.maxFrames(),
                                    audioRunOptions.maxSeconds(),
                                    audioRunOptions.quality(),
                                    effectiveAudioFormat,
                                    effectiveAudioBitrateKbps,
                                    audioRunOptions.channels(),
                                    audioRunOptions.codecDecode(),
                                    audioRunOptions.randomSeed(),
                                    audioRunOptions.disablePolish(),
                                    audioRunOptions.disableNormalize(),
                                    audioRunOptions.gainDb(),
                                    audioRunOptions.peakDb(),
                                    audioRunOptions.fadeMs(),
                                    audioRunOptions.trimSilence(),
                                    audioRunOptions.trimDbfs(),
                                    audioRunOptions.trimPaddingMs(),
                                    audioRunOptions.streamChunkKb(),
                                    audioRunOptions.streamProgressFrames(),
                                    audioRunOptions.disableStreamProgress(),
                                    audioRunOptions.streamPcm(),
                                    audioRunOptions.liveAudio(),
                                    audioRunOptions.disableLowLatency(),
                                    effectiveFlacCompression),
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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

<<<<<<< HEAD
            if (!quietRouteResolutionOutput() && !enableJsonSse) {
=======
            if (!quietRouteResolutionOutput() && !responseDeliveryOptions.openAiSse()) {
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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

<<<<<<< HEAD
            if (explicitJavaEngine() && SafetensorRunModelSourceResolver.isSafetensorModelPath(finalLocalPath)
                    && !directSafetensorEligible) {
                System.err.println("Error: --java requested the pure-Java safetensor engine, but it cannot run this request: "
                        + DirectSafetensorRunCliPolicy.declineReason(
                                finalLocalPath,
                                prompt,
                                conversationSessionOptions.sessionId(),
                                textRunOptions.grammar(),
                                directInferenceEngine() != null)
=======
            if (explicitJavaEngine() && RunModelPathPolicy.isSafetensorModelPath(finalLocalPath)
                    && !directSafetensorEligible) {
                System.err.println("Error: --java requested the pure-Java safetensor engine, but it cannot run this request: "
                        + directSafetensorDeclineReason(finalLocalPath)
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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
<<<<<<< HEAD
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
=======
                java.io.ByteArrayOutputStream imageBuffer = new java.io.ByteArrayOutputStream();
                StreamingAudioOutputSession audioOutput = new StreamingAudioOutputSession();
                LivePcmAudioPlayer liveAudioSink = new LivePcmAudioPlayer(audioRunOptions.liveAudio());
                java.util.concurrent.atomic.AtomicReference<java.util.Map<String, Object>> metricsRef = new java.util.concurrent.atomic.AtomicReference<>();
                java.util.concurrent.atomic.AtomicInteger tokenCount = new java.util.concurrent.atomic.AtomicInteger(0);
                java.util.concurrent.atomic.AtomicLong firstTokenTime = new java.util.concurrent.atomic.AtomicLong(0);
                java.util.concurrent.atomic.AtomicLong lastTokenTime = new java.util.concurrent.atomic.AtomicLong(0);
                tech.kayys.aqli.audio.output.StreamingAudioChunkRouter audioChunkRouter =
                        new tech.kayys.aqli.audio.output.StreamingAudioChunkRouter(
                                audioOutput, mediaOutputHandler()::resolveAudioOutputPath, liveAudioSink::write);
                tech.kayys.aqli.cli.commands.run.stream.RunStreamChunkHandler chunkHandler =
                        new tech.kayys.aqli.cli.commands.run.stream.RunStreamChunkHandler(
                                imageBuffer,
                                chunk -> audioChunkRouter.accept(chunk.getDelta(), chunk.metadata()),
                                delta -> {
                                    if (responseDeliveryOptions.openAiSse()) {
                                        printOpenAiSseDelta(request.getRequestId(), request.getModel(), delta);
                                    } else {
                                        System.out.print(delta);
                                        System.out.flush();
                                    }
                                },
                                delta -> {
                                    if (!responseDeliveryOptions.openAiSse()) {
                                        System.out.print("\r" + ChatUIRenderer.CYAN + delta + ChatUIRenderer.RESET + "  ");
                                        System.out.flush();
                                    }
                                },
                                metricsRef::set,
                                tokenCount,
                                firstTokenTime,
                                lastTokenTime);
                long streamStartTime = System.currentTimeMillis();
                String streamFinalLocalPath = finalLocalPath;

                var stream = sdk.streamCompletion(request);
                if (stream == null) {
                    System.err.println("Error: No provider available to handle inference for model '" + modelId
                            + "' (format: " + format + ", provider: " + providerId + ").");
                    requestProcessExit(1);
                    return;
                }

                RunStreamExecutionCoordinator.Result streamResult =
                        new RunStreamExecutionCoordinator().execute(
                                stream,
                                () -> sdk.streamCompletion(llamaCppFallbackRequest(request)),
                                () -> pluginChecker != null && pluginChecker.hasProvider("llamacpp"),
                                chunkHandler::accept,
                                () -> {
                                    liveAudioSink.close();
                                    long duration = RunStreamMetrics.observedStreamDurationMillis(
                                            streamStartTime, System.currentTimeMillis(), lastTokenTime);
                                    handleOutputs(imageBuffer, audioOutput, metricsRef.get());
                                    double tps = tokenCount.get() / (Math.max(1, duration) / 1000.0);
                                    Double ttftMs = RunStreamMetrics.timeToFirstTokenMillis(metricsRef.get(), streamStartTime, firstTokenTime);
                                    Map<String, Object> streamMetrics = RunStreamMetrics.observedStreamMetrics(
                                            effectiveExecutionRouteMetadata(metricsRef.get()),
                                            tokenCount.get(),
                                            duration,
                                            ttftMs);
                                    RouteBenchmarkProfileCoordinator.record(
                                            request.getModel(),
                                            streamFinalLocalPath,
                                            streamMetrics,
                                            tokenCount.get(),
                                            duration,
                                            audioOutput.hasOutput(),
                                            AudioRunStatsRenderer::isAudioMetadata);
                                    if (responseDeliveryOptions.openAiSse()) {
                                        printOpenAiSseFinal(request.getRequestId(), request.getModel());
                                    } else {
                                        RunResponseCompletionCoordinator.printStats(uiRenderer, 
                                                tokenCount.get(),
                                                duration,
                                                tps,
                                                ttftMs,
                                                streamMetrics,
                                                audioOutput.hasOutput(),
                                                isNoBanner() || isNoInfo(),
                                                responseDeliveryOptions.openAiSse(),
                                                isNoBanner());
                                    }
                                },
                                error -> {
                                    liveAudioSink.close();
                                    closeAudioOutputQuietly(audioOutput);
                                    uiRenderer.printError(
                                            error == null ? "Stream failed" : error.getMessage(), false);
                                    printProviderHintFromError(error);
                                },
                                () -> {
                                    liveAudioSink.close();
                                    closeAudioOutputQuietly(audioOutput);
                                },
                                error -> {
                                    System.err.println("Warning: stream provider failed: "
                                            + (error == null ? "unknown" : error.getMessage()));
                                    System.err.println(
                                            "Attempting streaming fallback to provider 'llamacpp' (llama.cpp)...");
                                });
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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
<<<<<<< HEAD
                } catch (SdkException | RuntimeException createEx) {
                    // Attempt fallback to local llama.cpp provider if available
                    if (LlamaCppFallbackCliHandler.tryFallbackToLlamaCpp(
                            sdk, pluginChecker, createEx, request, this::printResponse, this::requestProcessExit)) {
=======
                } catch (Throwable createEx) {
                    // Attempt fallback to local llama.cpp provider if available
                    if (tryFallbackToLlamaCpp(createEx, request, startTime)) {
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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

<<<<<<< HEAD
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
=======
    static InferenceRequest llamaCppFallbackRequest(InferenceRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Inference request is required for llama.cpp fallback");
        }
        return request.toBuilder().preferredProvider("llamacpp").build();
    }

    private boolean tryFallbackToLlamaCpp(Throwable cause, InferenceRequest request, long startTime) {
        try {
            if (pluginChecker == null) return false;
            if (!pluginChecker.hasProvider("llamacpp")) return false;
        } catch (Exception e) {
            return false;
        }

        System.err.println("Warning: primary provider failed: " + (cause == null ? "unknown" : cause.getMessage()));
        System.err.println("Attempting fallback to provider 'llamacpp' (llama.cpp)...");
        try {
            try {
                
            } catch (Throwable ignore) {}
            InferenceResponse fallbackResponse = sdk.createCompletion(llamaCppFallbackRequest(request));
            printResponse(fallbackResponse);
            requestProcessExit();
            return true;
        } catch (Throwable fallbackErr) {
            System.err.println("Fallback to 'llamacpp' failed: " + fallbackErr.getMessage());
            return false;
        }
    }

    private void printMetalRuntimeStatus() {
        var status = CliMetalRuntime.status();
        if (status.errorMessage() != null) {
            System.out.println(ChatUIRenderer.YELLOW + "⚠️  Unable to verify Metal runtime status: " + status.errorMessage() + ChatUIRenderer.RESET);
        } else if (status.active()) {
            System.out.println(ChatUIRenderer.GREEN + "✓ Metal native backend active: " + status.deviceName() + ChatUIRenderer.RESET);
        } else {
            System.out.println(ChatUIRenderer.YELLOW + "⚠️  Metal native backend NOT active (device: " + status.deviceName() + "), using CPU fallback path" + ChatUIRenderer.RESET);
        }
    }

    private boolean isMetalNativeRuntimeActive() {
        return CliMetalRuntime.isNativeActive();
    }

    private void ensureMetalRuntimeInitialized() {
        CliMetalRuntime.initialize();
    }

    private boolean repairOrRejectPositionalArgs() {
        if (positionalArgs == null || positionalArgs.isEmpty()) {
            return true;
        }

        if (positionalArgs.size() == 1
                && outputPath == null
                && audioRunOptions.voice() != null
                && audioRunOptions.voice().contains("--output")) {
            String repairedVoice = audioRunOptions.voice().substring(0, audioRunOptions.voice().indexOf("--output")).trim();
            if (!repairedVoice.isBlank()) {
                outputPath = positionalArgs.get(0);
                audioRunOptions = audioRunOptions.withVoice(repairedVoice);
                positionalArgs = List.of();
                System.err.println("Warning: detected a missing space before --output; interpreting as "
                        + "--voice \"" + repairedVoice + "\" --output " + outputPath);
                return true;
            }
        }
        System.err.println("Error: unexpected positional argument"                + (positionalArgs.size() == 1 ? "" : "s")
                + ": " + String.join(" ", positionalArgs));
        if (audioRunOptions.voice() != null && audioRunOptions.voice().contains("--output")) {
            System.err.println("Hint: add a space before --output, for example:");
            System.err.println("  --voice \"" + audioRunOptions.voice().substring(0, audioRunOptions.voice().indexOf("--output")).trim()
                    + "\" --output " + positionalArgs.get(0));
        }
        return false;
    }

    private boolean verifyAudioMetadataSidecar() {
        return MediaMetadataSidecarCliHandler.verifyAudioMetadataSidecar(mediaMetadataOptions.audioVerifyPath(), outputPath);
    }

    private boolean refreshAudioMetadataSidecar() {
        return MediaMetadataSidecarCliHandler.refreshAudioMetadataSidecar(mediaMetadataOptions.audioRefreshPath(), outputPath);
    }

    private boolean verifyImageMetadataSidecar() {
        return MediaMetadataSidecarCliHandler.verifyImageMetadataSidecar(imageMetadataOptions.imageVerifyPath(), outputPath);
    }

    private boolean refreshImageMetadataSidecar() {
        return MediaMetadataSidecarCliHandler.refreshImageMetadataSidecar(imageMetadataOptions.imageRefreshPath(), outputPath);
    }

    private boolean loadAudioMetadataReplayIfRequested() {
        if (audioReplayOptions.replayPath() == null || audioReplayOptions.replayPath().isBlank()) {
            return true;
        }
        try {
            Path sidecarPath = Path.of(audioReplayOptions.replayPath());
            if (!Files.isRegularFile(sidecarPath)) {
                System.err.println("Error: audio metadata replay file not found: " + audioReplayOptions.replayPath());
                return false;
            }
            AudioMetadataReplayParser.Plan plan = new AudioMetadataReplayParser().parse(sidecarPath);
            if (plan == null) {
                System.err.println("Error: invalid audio metadata replay file: " + audioReplayOptions.replayPath());
                return false;
            }
            boolean outputExplicit = outputPath != null && !outputPath.isBlank();
            applyAudioMetadataReplayPlan(plan);
            if (!outputExplicit && (outputPath == null || outputPath.isBlank())) {
                outputPath = defaultAudioReplayOutputPath(plan.outputPath(), audioRunOptions.format());
            }
            if (!ttsVoicesJsonOutput()) {
                System.out.println("Loaded TTS replay metadata: " + sidecarPath.toAbsolutePath().normalize());
            }
            return true;
        } catch (Exception e) {
            System.err.println("Error: failed to load audio metadata replay file: " + e.getMessage());
            return false;
        }
    }

    private void applyAudioMetadataReplayPlan(AudioMetadataReplayParser.Plan plan) {
        audioRunOptions = audioRunOptions.withReplayPlan(plan);
        for (AudioMetadataReplayParser.ReplayOption option : plan.options()) {
            Object value = option.value();
            switch (option.option()) {
                case MODEL -> applyReplayModelTarget((String) value);
                case MODEL_DIR -> {
                    if (modelDir == null || modelDir.isBlank()) modelDir = (String) value;
                }
                case MODEL_FILE -> {
                    if (modelFile == null || modelFile.isBlank()) modelFile = (String) value;
                }
                case MODEL_PATH -> {
                    if (modelPath == null || modelPath.isBlank()) modelPath = (String) value;
                }
                case PROVIDER -> {
                    if (providerId == null || providerId.isBlank()) providerId = (String) value;
                }
                case RUNNER -> {
                    if (runner == null || runner.isBlank()) runner = (String) value;
                }
                case PROMPT -> {
                    if (prompt == null || prompt.isBlank()) prompt = (String) value;
                }
            }
        }
    }

    private void applyReplayModelTarget(String value) {
        if (value == null || value.isBlank()
                || (modelId != null && !modelId.isBlank())
                || (modelDir != null && !modelDir.isBlank())
                || (modelFile != null && !modelFile.isBlank())
                || (modelPath != null && !modelPath.isBlank())) {
            return;
        }
        try {
            Path path = Path.of(value);
            if (Files.isDirectory(path)) {
                modelDir = value;
                return;
            }
            if (Files.isRegularFile(path)) {
                modelFile = value;
                return;
            }
        } catch (Exception ignored) {
        }
        modelId = value;
    }


    private static String jsonNodeText(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        return node.asText();
    }

    private String defaultAudioReplayOutputPath(String originalOutputPath, String replayAudioFormat) {
        return AudioReplayOutputPathResolver.resolve(originalOutputPath, replayAudioFormat).toString();
    }

    AudioRunOptions audioRunOptions() {
        return audioRunOptions;
    }

    TtsOperationsRunOptions ttsOperationsOptions() {
        return ttsOperationsOptions;
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    }

    TtsVoiceDiscoveryRunOptions ttsVoiceDiscoveryOptions() {
        return ttsVoiceDiscoveryOptions;
    }

<<<<<<< HEAD
=======
    private boolean validateTtsAudioCliOptions() {
        return TtsCliOptionsValidator.validateGenerationOptions(audioRunOptions);
    }

    AudioQualityPreset audioQualityPreset() {
        return TtsCliOptionsValidator.audioQualityPreset(audioRunOptions.quality());
    }

    String effectiveAudioFormat(AudioQualityPreset preset) {
        return TtsCliOptionsValidator.effectiveAudioFormat(audioRunOptions.format(), preset);
    }

    Integer effectiveAudioBitrateKbps(AudioQualityPreset preset, String effectiveAudioFormat) {
        return TtsCliOptionsValidator.effectiveAudioBitrateKbps(audioRunOptions.bitrateKbps(), preset, effectiveAudioFormat);
    }

    Integer effectiveFlacCompression(AudioQualityPreset preset, String effectiveAudioFormat) {
        return TtsCliOptionsValidator.effectiveFlacCompression(audioRunOptions.flacCompression(), preset, effectiveAudioFormat);
    }


>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    private boolean isNoBanner() {
        return presentationOptions.noBanner() || presentationOptions.onlyText();
    }

    private boolean isNoInfo() {
        return presentationOptions.noInfo() || presentationOptions.onlyText();
    }

    String effectiveTtsVoiceSelector() {
        return audioRunOptions.effectiveVoiceSelector();
    }

<<<<<<< HEAD
    private boolean ttsVoicesJsonOutput() {
        return jsonMode || ttsVoiceDiscoveryOptions.listVoicesJson();
=======
    private int printTtsVoices(String modelId, String finalLocalPath) {
        return new MossTtsCliDiagnosticsHandler(this).printTtsVoices(modelId, finalLocalPath);
    }

    private boolean ttsVoicesJsonOutput() {
        return responseDeliveryOptions.jsonOutput() || ttsVoiceDiscoveryOptions.listVoicesJson();
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    }

    private boolean quietRouteResolutionOutput() {
        return ttsVoicesJsonOutput() || routeReportOptions.enabled() || isNoBanner();
    }

    boolean shouldAllowRepositoryResolutionDuringRouteReport() {
<<<<<<< HEAD
        return routeReportOptions.allowsRepositoryResolution();
=======
        return !routeReportOptions.enabled() || routeReportOptions.allowPull();
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    }

    private String routeExecutionProviderId(String provider, String localPath) {
        return RouteExecutionProviderResolver.resolve(
<<<<<<< HEAD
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

=======
                provider, localPath, SafetensorArtifactPathPolicy::isSafetensorCheckpointDir, SafetensorArtifactPathPolicy::isSafetensorWeightFile);
    }

    private int printOnnxDiagnostics(String modelId, String finalLocalPath) {
        return new OnnxDiagnosticsCliHandler(prompt, onnxModelVariantOptions.variant(), onnxDiagnosticsOptions.probeImageTokens(), onnxDiagnosticsOptions.probeDecodeTokens())
                .printOnnxDiagnostics(modelId, finalLocalPath);
    }

    private int printOnnxVisionProbe(String modelId, String finalLocalPath, boolean includePipelineGraphs) {
        return new OnnxDiagnosticsCliHandler(prompt, onnxModelVariantOptions.variant(), onnxDiagnosticsOptions.probeImageTokens(), onnxDiagnosticsOptions.probeDecodeTokens())
                .printOnnxVisionProbe(modelId, finalLocalPath, normalizedInputImagePaths(), includePipelineGraphs);
    }

    private List<String> normalizedInputImagePaths() {
        List<String> images = new ArrayList<>();
        addInputImage(images, visionInputOptions.inputImagePath());
        if (visionInputOptions.inputImagePaths() != null) {
            for (String image : visionInputOptions.inputImagePaths()) {
                addInputImage(images, image);
            }
        }
        return List.copyOf(images);
    }

    private void addInputImage(List<String> images, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        Path path = expandCliPath(value.trim()).toAbsolutePath().normalize();
        String normalized = path.toString();
        if (!images.contains(normalized)) {
            images.add(normalized);
        }
    }

    private boolean validateInputImages(List<String> images) {
        boolean ok = true;
        for (String image : images) {
            Path path = Path.of(image);
            if (!Files.isRegularFile(path)) {
                System.err.println("Error: input image not found: " + image);
                ok = false;
            }
        }
        return ok;
    }

    private Path existingCliPath(String value) {
        return CliPathUtils.existingCliPath(value);
    }

    private Path expandCliPath(String value) {
        return CliPathUtils.expandCliPath(value);
    }



    private int printTtsDiagnostics(String modelId, String finalLocalPath) {
        return new MossTtsCliDiagnosticsHandler(this).printTtsDiagnostics(modelId, finalLocalPath);
    }

    private int warmupMossTts(String modelId, String finalLocalPath) {
        return new MossTtsCliDiagnosticsHandler(this).warmupMossTts(modelId, finalLocalPath);
    }

    private int pruneMossTtsOptimizedCache(String modelId, String finalLocalPath) {
        return new MossTtsCliDiagnosticsHandler(this).pruneMossTtsOptimizedCache(modelId, finalLocalPath);
    }


    private boolean allowsPromptlessExtensionRun(String modelId, String finalLocalPath) {
        return looksLikeWebWorldReference(modelId) || looksLikeWebWorldReference(finalLocalPath);
    }

    private boolean looksLikeWebWorldReference(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        String normalized = value.toLowerCase(Locale.ROOT);
        if (normalized.contains("webworld")) {
            return true;
        }
        try {
            Path path = Paths.get(value);
            if (Files.isRegularFile(path)) {
                path = path.getParent();
            }
            if (path != null && Files.isDirectory(path)) {
                if (path.toAbsolutePath().normalize().toString().toLowerCase(Locale.ROOT).contains("webworld")) {
                    return true;
                }
                Path readme = path.resolve("README.md");
                if (Files.isRegularFile(readme)) {
                    String text = Files.readString(readme).toLowerCase(Locale.ROOT);
                    return text.contains("webworld") && text.contains("world model");
                }
            }
        } catch (Exception ignored) {
            // Treat non-path model references with the text checks above.
        }
        return false;
    }


>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    boolean isOffline() {
        return modelRepositoryOptions != null && modelRepositoryOptions.offline();
    }

<<<<<<< HEAD
    private LocalModelIndex.Entry autoPullHfRepositoryForRunIfNeeded(String requestedModel, String preferredFormat)
            throws Exception {
        return HuggingFaceRunModelFallback.resolve(
                requestedModel,
                preferredFormat,
                new HuggingFaceRunModelFallback.Options(
=======
    private LocalModelIndex.Entry resolveModelPreparationRepositoryFallback(
            RunModelPreparationResolver.ModelReference reference) {
        try {
            return autoPullHfRepositoryForRunIfNeeded(
                    reference.modelId(), reference.preferredFormat());
        } catch (Exception repositoryFallbackFailure) {
            throw new IllegalStateException(
                    "Failed to resolve the Hugging Face repository fallback",
                    repositoryFallbackFailure);
        }
    }

    private LocalModelIndex.Entry autoPullHfRepositoryForRunIfNeeded(String requestedModel, String preferredFormat)
            throws Exception {
        return HuggingFaceRunRepositoryResolver.resolve(
                new HuggingFaceRunRepositoryResolver.Options(
                        requestedModel,
                        preferredFormat,
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
                        providerId,
                        isMcpProvider(),
                        modelRepositoryOptions.offline(),
                        modelRepositoryOptions.force(),
                        modelRepositoryOptions.branch(),
                        quietRouteResolutionOutput(),
                        ttsVoicesJsonOutput()),
<<<<<<< HEAD
                sdk);
    }


    private void printQuantizationInfo() {
        QuantizationCliRenderer.print(quantizationOptions, isNoBanner());
=======
                sdk,
                this::findLocalIndexEntry,
                LocalModelIndex::refreshFromDisk,
                System.out::println,
                System.err::println,
                new tech.kayys.aqli.cli.commands.progress.HuggingFacePullProgressRenderer(
                        ModelSourceResolver.huggingFaceRepositoryId(requestedModel),
                        quietRouteResolutionOutput(),
                        System.out));
    }

    private Optional<LocalModelIndex.Entry> findLocalIndexEntry(String repoId, String preferredFormat) {
        return LocalModelIndexResolver.find(
                repoId,
                preferredFormat,
                (ref, format) -> format == null
                        ? LocalModelIndex.find(ref)
                        : LocalModelIndex.find(ref, format));
    }


    private String resolveTtsCodecReference(String ref) {
        return new MossTtsCliDiagnosticsHandler(this).resolveTtsCodecReference(ref);
    }

    private boolean ensureMossTtsCodecAvailableIfNeeded(String modelId, String finalLocalPath) {
        return new MossTtsCliDiagnosticsHandler(this).ensureMossTtsCodecAvailableIfNeeded(modelId, finalLocalPath);
    }

    private String displayPath(Path path) {
        return CliPathUtils.displayPath(path);
    }

    private boolean allowCpuFallbackWhenMetalRequested() {
        return CliMetalRuntime.allowCpuFallbackWhenMetalRequested();
    }

    private void printQuantizationInfo() {
        if (quantizeStrategy == null || quantizeStrategy.isBlank() || isNoBanner()) {
            return;
        }

        String effective = RunModelPathPolicy.effectiveQuantizationStrategy(quantizeStrategy);
        String effectiveKv = RunModelPathPolicy.effectiveKvQuantization(quantizeKv);
        System.out.println("Quantization: " + quantizeStrategy.toLowerCase()
                + (effective.equalsIgnoreCase(quantizeStrategy) ? "" : " -> " + effective)
                + " (" + quantizeBits + "-bit)");
        if (quantizeKv != null && !quantizeKv.equalsIgnoreCase("none")) {
            System.out.println("KV cache quantization: " + quantizeKv.toLowerCase()
                    + (effectiveKv.equalsIgnoreCase(quantizeKv) ? "" : " -> " + effectiveKv));
        } else {
            System.out.println("KV cache quantization: off");
        }
        System.out.println("--------------------------------------------------");
    }

    private boolean shouldUseDirectSafetensorRunPath(String currentProvider, String localPath) {
        Path checkpointPath = RunModelPathPolicy.resolveSafetensorCheckpointPath(localPath);
        return DirectSafetensorRoutePolicy.shouldUseDirectRun(
                currentProvider,
                checkpointPath,
                checkpointPath != null && SafetensorArtifactPathPolicy.isSafetensorCheckpointDir(checkpointPath.toString()),
                conversationSessionOptions.sessionId(),
                textRunOptions.grammar(),
                prompt,
                directInferenceEngine() != null);
    }

    private String effectiveRunSystemPrompt(String providerId, String localPath) {
        return DirectSafetensorRoutePolicy.effectiveSystemPrompt(
                systemPromptOptions.systemPrompt(),
                directSafetensorRunProfile(providerId, localPath));
    }

    private DirectSafetensorRunProfile directSafetensorRunProfile(String providerId, String localPath) {
        return DirectSafetensorRoutePolicy.profileForProvider(
                providerId,
                RunModelPathPolicy.resolveSafetensorCheckpointPath(localPath));
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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
<<<<<<< HEAD
        return StandaloneRunPolicy.shouldUseLiteRtStandalone(
=======
        return LiteRtStandaloneRunCoordinator.shouldUse(
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
                routeReportOptions.enabled(),
                Boolean.parseBoolean(System.getProperty("aqli.cli.enable_standalone_litert_fast_path", "true")),
                prompt,
                providerId,
<<<<<<< HEAD
                ModelFormatResolver.looksLikeLiteRtLmPath(localPath),
                StandaloneRunPolicy.isSimpleTextRun(standaloneTextRunOptions()));
    }

    boolean shouldUseStandaloneGgufRun() {
        return StandaloneRunPolicy.shouldUseGgufStandalone(
=======
                localPath,
                isSimpleStandaloneTextRun());
    }

    String[] buildStandaloneLiteRtRunArgs(String localPath) {
        return LiteRtStandaloneRunArguments.toArgs(
                localPath, prompt, textRunOptions.maxTokens(), textRunOptions.temperature(), textRunOptions.topK(), textRunOptions.topP());
    }

    private boolean tryStandaloneLiteRtRun(String localPath) {
        return LiteRtStandaloneRunCoordinator.execute(
                routeReportOptions.enabled(),
                Boolean.parseBoolean(System.getProperty("aqli.cli.enable_standalone_litert_fast_path", "true")),
                prompt,
                providerId,
                localPath,
                isSimpleStandaloneTextRun(),
                this::buildStandaloneLiteRtRunArgs,
                LiteRtLmStandaloneRunner::run,
                this::requestProcessExit,
                System::exit);
    }

    private boolean tryCachedGemma4MobileQatLiteRtRun(boolean providerExplicit) {
        return tryCachedGemma4MobileQatLiteRtRun(providerExplicit, providerId);
    }

    private boolean tryCachedGemma4MobileQatLiteRtRun(boolean providerExplicit, String requestedProviderId) {
        CachedGemma4LiteRtRunCoordinator.Result result = CachedGemma4LiteRtRunCoordinator.execute(
                shouldUseCachedGemma4MobileQatLiteRtRun(providerExplicit, requestedProviderId),
                modelId,
                providerExplicit,
                preferAlternateRuntime,
                this::findCachedGemma4MobileQatLiteRtPath,
                this::buildStandaloneLiteRtRunArgs,
                LiteRtLmStandaloneRunner::run,
                this::requestProcessExit,
                System::exit);
        if (result.selected()) {
            providerId = result.providerId();
        }
        return result.handled();
    }

    private Optional<String> findCachedGemma4MobileQatLiteRtPath(String modelRef) {
        return SafetensorModelSourceResolver.findSafetensorIndexEntry(modelRef)
                .map(entry -> entry.path);
    }

    boolean shouldUseCachedGemma4MobileQatLiteRtRun(boolean providerExplicit) {
        return shouldUseCachedGemma4MobileQatLiteRtRun(providerExplicit, providerId);
    }

    boolean shouldUseCachedGemma4MobileQatLiteRtRun(boolean providerExplicit, String requestedProviderId) {
        return CachedGemma4LiteRtRunPolicy.shouldUse(new CachedGemma4LiteRtRunPolicy.Request(
                Boolean.parseBoolean(System.getProperty("aqli.cli.enable_cached_gemma4_litert_fast_path", "true")),
                modelId,
                modelFile,
                modelDir,
                modelPath,
                requestedProviderId,
                providerExplicit,
                isSimpleStandaloneTextRun()));
    }

    boolean shouldUseStandaloneGgufRun() {
        return GgufStandaloneRunPolicy.shouldUse(new GgufStandaloneRunPolicy.Request(
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
                routeReportOptions.enabled(),
                prompt,
                providerId,
                GgufRouteAliasPolicy.isProviderAlias(providerId),
                GgufRouteAliasPolicy.isPluginAlias(pluginId),
                hasExplicitGgufEngine(),
<<<<<<< HEAD
                requestsSafetensorModel(),
                explicitLlamaCppEngine(),
                forceGguf,
                ModelFormatResolver.isGgufFormat(format),
                ModelFormatResolver.looksLikeGgufPath(modelFile),
                ModelFormatResolver.looksLikeGgufPath(modelPath),
                ModelFormatResolver.looksLikeGgufPath(modelId));
=======
                SafetensorModelSourceResolver.requestsSafetensorModel(new SafetensorModelSourceResolver.Request(format, modelDir, modelFile, modelPath, modelId)),
                explicitLlamaCppEngine(),
                forceGguf,
                isGgufFormat(format),
                RunModelPathPolicy.looksLikeGgufPath(modelFile),
                RunModelPathPolicy.looksLikeGgufPath(modelPath),
                RunModelPathPolicy.looksLikeGgufPath(modelId)));
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    }

    String[] buildStandaloneGgufStandaloneRunnerArgs() {
        return buildStandaloneGgufStandaloneRunnerArgs(false);
    }

    String[] buildStandaloneGgufStandaloneRunnerArgs(boolean suppressBanner) {
<<<<<<< HEAD
        return GgufStandaloneRunArguments.build(new GgufStandaloneRunArguments.Request(
                suppressBanner,
                isNoBanner(),
                isNoInfo(),
                presentationOptions.raw(),
                presentationOptions.debugPrompt(),
=======
        return GgufStandaloneRunArgumentsFactory.toArgs(new GgufStandaloneRunArgumentsFactory.Request(
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
                modelFile,
                modelPath,
                modelId,
                prompt,
                textRunOptions.maxTokens(),
                textRunOptions.temperature(),
                textRunOptions.topK(),
                textRunOptions.topP(),
<<<<<<< HEAD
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
=======
                engineSelectionOptions.benchmark(),
                engineSelectionOptions.javaNative(),
                engineSelectionOptions.llamaCpp(),
                engineSelectionOptions.engine(),
                engineSelectionOptions.backend(),
                parentCommand != null && parentCommand.isUseCpu(),
                parentCommand == null ? null : parentCommand.platform(),
                providerId,
                suppressBanner || isNoBanner(),
                isNoInfo(),
                presentationOptions.raw(),
                presentationOptions.debugPrompt()));
    }

    private boolean tryStandaloneGgufRun() {
        return tryStandaloneGgufRun(false);    }

    private boolean tryStandaloneGgufRun(boolean suppressBanner) {
        if (!shouldUseStandaloneGgufRun()) {
            return false;
        }
        return GgufStandaloneRunExecutor.execute(
                buildStandaloneGgufStandaloneRunnerArgs(suppressBanner),
                GgufStandaloneRunner::run,
                this::requestProcessExit,
                System::exit,
                GgufStandaloneRunner::hardExitAfterRun,
                GgufStandaloneRunner::hardExitProcess);
    }

    private boolean hasExplicitGgufEngine() {
        return GgufCliEngineOptionResolver.isExplicit(
                engineSelectionOptions.benchmark(),
                engineSelectionOptions.javaNative(),
                engineSelectionOptions.llamaCpp(),
                engineSelectionOptions.engine());
    }

    private boolean isSimpleStandaloneTextRun() {
        return StandaloneTextRunPolicy.isEligible(new StandaloneTextRunPolicy.Request(
                systemPromptOptions.systemPrompt(),
                textRunOptions.grammar(),
                conversationSessionOptions.sessionId(),
                toolInvocationOptions.toolChoice(),
                retrievalContextOptions.embeddingModel(),
                visionInputOptions.inputImagePath(),
                isEmpty(toolInvocationOptions.toolFiles()),
                isEmpty(toolInvocationOptions.mcpTools()),
                isEmpty(retrievalContextOptions.contexts()),
                isEmpty(retrievalContextOptions.files()),
                isEmpty(visionInputOptions.inputImagePaths()),
                responseDeliveryOptions.jsonOutput(),
                responseDeliveryOptions.openAiSse(),
                visionInputOptions.ocrMode(),
                ocrOutputOptions.structuredJson(),
                ocrOutputOptions.jsonOutputPath(),
                ocrOutputOptions.overlayOutputPath()));
    }


    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static boolean isEmpty(List<?> values) {
        return values == null || values.isEmpty();
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    }

    private boolean explicitJavaEngine() {
        return "direct".equals(SafetensorEngineHintPolicy.backendFor(GgufCliEngineOptionResolver.resolve(engineSelectionOptions.benchmark(), engineSelectionOptions.javaNative(), engineSelectionOptions.llamaCpp(), engineSelectionOptions.engine())));
    }

    private boolean explicitLlamaCppEngine() {
        return "gguf".equals(SafetensorEngineHintPolicy.backendFor(GgufCliEngineOptionResolver.resolve(engineSelectionOptions.benchmark(), engineSelectionOptions.javaNative(), engineSelectionOptions.llamaCpp(), engineSelectionOptions.engine())));
    }

<<<<<<< HEAD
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
=======
    /** {@code --direct}, or {@code --java} on a safetensor checkpoint (same engine, same flag spirit as GGUF). */
    private boolean effectiveDirect(String localPath) {
        return direct || (explicitJavaEngine() && RunModelPathPolicy.isSafetensorModelPath(localPath));
    }

    /** Why {@link DirectSafetensorRoutePolicy#shouldUseDirectRun} would decline, for an explicit --java. */
    private String directSafetensorDeclineReason(String localPath) {
        if (directInferenceEngine() == null) {
            return "the DirectInferenceEngine bean is not available in this runtime";
        }
        if (prompt == null || prompt.isBlank()) {
            return "the direct engine currently needs --prompt";
        }
        if (conversationSessionOptions.sessionId() != null && !conversationSessionOptions.sessionId().isBlank()) {
            return "--session is not supported by the direct engine";
        }
        if (textRunOptions.grammar() != null && !textRunOptions.grammar().isBlank()) {
            return "--grammar is not supported by the direct engine";
        }
        Path checkpoint = RunModelPathPolicy.resolveSafetensorCheckpointPath(localPath);
        if (checkpoint != null) {
            DirectSafetensorRunProfile profile = DirectSafetensorRunProfile.load(checkpoint);
            if (profile.nativeBf16Matvec()) {
                return "this checkpoint uses the guarded native-BF16 profile, which is not enabled for direct CLI runs";
            }
            if (!DirectSafetensorRoutePolicy.isArchitectureSupported(profile.config())) {
                return DirectSafetensorRoutePolicy.architectureDeclineReason(profile.config());
            }
        }
        return "the direct run policy declined this checkpoint";
    }

    /**
     * {@code --llamacpp} on a local safetensors checkpoint: llama.cpp cannot read safetensors, so
     * convert once (cached) and continue exactly as {@code --modelFile <that.gguf> --llamacpp}.
     *
     * @return {@code false} only when a conversion was needed and failed (message already printed)
     */
    private boolean prepareLlamaCppFromLocalSafetensor() {
        Path checkpoint = SafetensorModelSourceResolver.localCheckpointForConversion(new SafetensorModelSourceResolver.Request(format, modelDir, modelFile, modelPath, modelId));
        if (checkpoint == null) {
            return true;
        }
        try {
            Path convertedGguf = SafetensorGgufConversionCoordinator.convert(
                    checkpoint, ggufQuant, ggufOutType, line -> {
                        if (!quietRouteResolutionOutput()) {
                            System.err.println(line);
                        }
                    });
            modelFile = convertedGguf.toString();
            modelId = modelFile;
            modelDir = null;
            modelPath = null;
            format = "gguf";
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Error: GGUF conversion for --llamacpp was interrupted");
            return false;
        } catch (Exception e) {
            System.err.println("Error: --llamacpp needs a GGUF, and converting this safetensors checkpoint failed: "
                    + e.getMessage());
            return false;
        }
    }

    private boolean isGgufFormat(String value) {
        return ModelFormatResolver.isGgufFormat(value);
    }

    private String normalizeRequestedProvider(String rawProviderId) {
        return ModelFormatResolver.normalizeProvider(rawProviderId);
    }


    private record TtsVoiceListFilter(String language, String gender, List<String> terms) {
        private boolean hasFilters() {
            return language != null || gender != null || (terms != null && !terms.isEmpty());
        }

        private String describe() {
            List<String> parts = new ArrayList<>();
            if (language != null) {
                parts.add("lang=" + language);
            }
            if (gender != null) {
                parts.add("gender=" + gender);
            }
            if (terms != null && !terms.isEmpty()) {
                parts.add("search=" + String.join(" ", terms));
            }
            return parts.isEmpty() ? "(none)" : String.join(", ", parts);
        }
    }

    private boolean isProviderActive(String provider) {
        if (provider == null || provider.isBlank()) {
            return false;
        }
        try {
            java.util.List<Object> providers = java.util.List.of();
            if (providers == null || providers.isEmpty()) {
                return false;
            }
            String normalized = provider.trim().toLowerCase(Locale.ROOT);
            return providers.stream()
                    .map(Object::toString)
                    .filter(Objects::nonNull)
                    .map(id -> id.trim().toLowerCase(Locale.ROOT))
                    .anyMatch(normalized::equals);
        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean isRuntimeRouteActive(String runtimeId) {
        if (isProviderActive(runtimeId)) {
            return true;
        }
        String normalized = runtimeId == null ? "" : runtimeId.trim().toLowerCase(Locale.ROOT);
        if (!"gguf".equals(normalized)) {
            return false;
        }
        try {
            return pluginChecker != null
                    && pluginChecker.getRunnerPluginIds().stream()
                    .map(id -> id == null ? "" : id.toLowerCase(Locale.ROOT))
                    .anyMatch(id -> id.equals("gguf")
                            || id.equals("gguf-runner")
                            || id.contains("gguf"));
        } catch (Exception ignored) {
            return false;
        }
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    }

    private void printResponse(InferenceResponse response) {
        Map<String, Object> metadata = effectiveExecutionRouteMetadata(response.getMetadata());
        boolean structuredOutput = RunResponseContentRenderer.renderStructured(
<<<<<<< HEAD
                response, metadata, jsonMode,
=======
                response, metadata, responseDeliveryOptions.jsonOutput(),
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
                ocrOutputOptions.structuredJson(), ocrOutputOptions.jsonOutputPath(), ocrOutputOptions.overlayOutputPath(),
                System.out, System.err);

        if (!structuredOutput) {
            printExecutionRouteInfo(metadata);
<<<<<<< HEAD
            QuantizationCliRenderer.renderQuantCacheInfo(metadata, false).forEach(System.out::println);
            QuantizationCliRenderer.renderKvCacheQuantizationInfo(metadata).forEach(System.out::println);
=======
            printQuantCacheInfo(metadata);
            printKvCacheQuantizationInfo(metadata);
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
            System.out.println();
            RunResponseContentRenderer.renderText(response, presentationOptions.raw(), presentationOptions.debugPrompt(), System.out);
        }

<<<<<<< HEAD
        mediaOutputHandler().saveResponseMedia(metadata);

        RunResponseCompletionCoordinator.completeResponse(
                uiRenderer,
                response,
                metadata,
                structuredOutput || isNoInfo() || presentationOptions.onlyText(),
                enableJsonSse || jsonMode,
=======
        boolean audioResponse = metadata.containsKey("audio") || AudioRunStatsRenderer.isAudioMetadata(metadata);
        mediaOutputHandler().saveResponseMedia(metadata);

        double seconds = Math.max(response.getDurationMs() / 1000.0, 0.001);
        double tps = response.getTokensUsed() / seconds;
        int outputTokens = response.getOutputTokens() > 0 ? response.getOutputTokens() : response.getTokensUsed();
        RunResponseCompletionCoordinator.complete(
                uiRenderer,
                response.getModel(),
                metadata,
                response.getTokensUsed(),
                outputTokens,
                response.getDurationMs(),
                tps,
                RunStreamMetrics.timeToFirstTokenMillis(metadata),
                audioResponse,
                structuredOutput || isNoInfo() || presentationOptions.onlyText(),
                responseDeliveryOptions.openAiSse() || responseDeliveryOptions.jsonOutput(),
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
                isNoBanner());
    }

    private void printExecutionRouteInfo(Map<String, Object> metadata) {
        ExecutionRouteTerminalRenderer.print(metadata, isNoBanner(), System.out::println);
    }

    private Map<String, Object> effectiveExecutionRouteMetadata(Map<String, Object> responseMetadata) {
        return ExecutionRouteMetadata.effective(forcedExecutionRouteMetadata, responseMetadata);
    }

<<<<<<< HEAD
=======
    private void printQuantCacheInfo(Map<String, Object> metadata) {
        if (metadata == null || metadata.isEmpty()) {
            return;
        }
        Object state = metadata.get("quant_cache_state");
        if (state == null) {
            return;
        }
        StringBuilder line = new StringBuilder("Quant cache: ").append(state);
        Object path = metadata.get("quant_cache_path");
        if (path != null) {
            line.append(" (").append(path).append(")");
        }
        System.out.println(line);
        System.out.println("--------------------------------------------------");
    }

    private void printKvCacheQuantizationInfo(Map<String, Object> metadata) {
        if (metadata == null || metadata.isEmpty()) {
            return;
        }
        Object state = metadata.get("kv_cache_quantization");
        if (state == null) {
            return;
        }
        System.out.println("Effective KV cache quantization: " + state);
        System.out.println("--------------------------------------------------");
    }

    private static String audioDefaultExtension(Map<String, Object> metadata) {
        if (metadata != null) {
            Object format = metadata.get("audio_format");
            if (format == null) {
                format = metadata.get("format");
            }
            if (format != null) {
                String extension = CliPathUtils.normalizeExtension(format.toString());
                if (CliPathUtils.isKnownAudioExtension(extension)) {
                    return extension;
                }
            }
        }
        return "wav";
    }

>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
    private MediaOutputCliHandler mediaOutputHandler() {
        return new MediaOutputCliHandler(
                outputPath,
                extension,
<<<<<<< HEAD
                MediaOutputCliHandler::audioDefaultExtension,
=======
                RunCommand::audioDefaultExtension,
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
                this::maybeWriteAudioMetadataSidecar,
                this::maybeWriteImageMetadataSidecar);
    }

<<<<<<< HEAD
=======
    private void handleOutputs(
            java.io.ByteArrayOutputStream imageBuffer,
            StreamingAudioOutputSession audioOutput,
            Map<String, Object> metadata) {
        mediaOutputHandler().handleOutputs(imageBuffer, audioOutput, metadata);
    }

    private void closeAudioOutputQuietly(StreamingAudioOutputSession audioOutput) {
        MediaOutputCliHandler.closeAudioOutputQuietly(audioOutput);
    }

    private void saveBuffer(java.io.ByteArrayOutputStream buffer, String defaultExt, String label) {
        saveBuffer(buffer, defaultExt, label, null);
    }

    private void saveBuffer(
            java.io.ByteArrayOutputStream buffer,
            String defaultExt,
            String label,
            Map<String, Object> metadata) {
        mediaOutputHandler().saveBuffer(buffer, defaultExt, label, metadata);
    }




    private static double defaultedDouble(Map<String, Object> metadata, String key) {
        Double value = RunStreamMetrics.metadataDouble(metadata, key);
        return value == null ? 0.0 : value;
    }

>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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

<<<<<<< HEAD
=======
    private Path replaceExtension(Path path, String newExt) {
        return CliPathUtils.replaceExtension(path, newExt);
    }

    static String normalizeExtension(String ext) {
        return CliPathUtils.normalizeExtension(ext);
    }

    static String pathExtension(Path path) {
        return CliPathUtils.pathExtension(path);
    }

    static boolean isKnownAudioExtension(String ext) {
        return CliPathUtils.isKnownAudioExtension(ext);
    }

    private void printOpenAiSseDelta(String requestId, String model, String delta) {
        long created = System.currentTimeMillis() / 1000L;
        String id = "chatcmpl-" + (requestId != null ? requestId : UUID.randomUUID().toString());
        String payload = String.format("{\"id\":\"%s\",\"object\":\"chat.completion.chunk\",\"created\":%d,\"model\":\"%s\",\"choices\":[{\"index\":0,\"delta\":{\"content\":\"%s\"},\"finish_reason\":null}]}",
                escapeJson(id), created, escapeJson(model != null ? model : ""), escapeJson(delta));
        System.out.println("data: " + payload);
    }

    private void printOpenAiSseFinal(String requestId, String model) {
        long created = System.currentTimeMillis() / 1000L;
        String id = "chatcmpl-" + (requestId != null ? requestId : UUID.randomUUID().toString());
        String payload = String.format("{\"id\":\"%s\",\"object\":\"chat.completion.chunk\",\"created\":%d,\"model\":\"%s\",\"choices\":[{\"index\":0,\"delta\":{},\"finish_reason\":\"stop\"}]}",
                escapeJson(id), created, escapeJson(model != null ? model : ""));
        System.out.println("data: " + payload);
        System.out.println("data: [DONE]");
    }

    private String escapeJson(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\r").replace("\t", "\\t");
    }

    private void printCompatibilityHintBeforeInference() {
        if (providerId == null || modelId == null) return;
        String provider = providerId.toLowerCase();
        String model = modelId.toLowerCase();
        if ("safetensor".equals(provider)) {
            if (model.contains("vlm") || model.contains("vision")) {
                System.err.println("Hint: 'safetensor' provider is text-oriented; VLM models may fail.");
            }
        } else if ("llamacpp".equals(provider) && !model.endsWith(".gguf")) {
            System.err.println("Hint: 'llamacpp' works best with GGUF models.");
        }
    }

    private void printProviderHintFromError(Throwable throwable) {
        String detail = throwable.getMessage() != null ? throwable.getMessage().toLowerCase() : "";
        if (detail.contains("429") || detail.contains("quota")) {
            System.err.println("Hint: Provider quota reached. Wait or switch provider.");
        }
    }

>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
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
<<<<<<< HEAD
=======

    private record ProviderLocalPathResolution(boolean ok, String localPath) {
    }
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
}