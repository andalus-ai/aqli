package tech.kayys.aqli.cli.commands.extensions;

import tech.kayys.aqli.cli.util.RouteBenchmarkCacheReportContract;
import tech.kayys.aqli.sdk.route.*;
import tech.kayys.aqli.safetensor.engine.route.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import tech.kayys.aqli.cli.util.ExtensionAvailabilityGate;
import tech.kayys.aqli.cli.util.ExtensionAvailabilityPolicy;
import tech.kayys.aqli.cli.util.ExternalPluginClasspath;
import tech.kayys.aqli.cli.util.ExternalPluginClasspathScope;
import tech.kayys.aqli.cli.util.ModelFamilyBundleGate;
import tech.kayys.aqli.cli.util.ModelFamilyBundleManifest;
import tech.kayys.aqli.cli.util.ModelFamilyContractViolationReports;
import tech.kayys.aqli.cli.util.ModelFamilyResolutionReportContract;
import tech.kayys.aqli.cli.util.PluginAvailabilityChecker;
import tech.kayys.aqli.cli.util.PluginDirectoryReadinessReports;
import tech.kayys.aqli.cli.util.PluginGateViolationReports;
import tech.kayys.aqli.cli.util.PluginGates;
import tech.kayys.aqli.cli.util.RouteBenchmarkCacheReportContract;
import tech.kayys.aqli.sdk.route.RoutePreflightDiagnosticContract;
import tech.kayys.aqli.sdk.route.RouteReportPayloadContract;
import tech.kayys.aqli.sdk.route.RunnerRouteReportContract;
import tech.kayys.aqli.cli.util.SulingAudioExtensionAvailabilityProvider;
import tech.kayys.aqli.cli.util.UnifiedRuntimeRequirementCompatibility;
import tech.kayys.aqli.cli.util.UnifiedRuntimeRequirementRecommendations;
import tech.kayys.aqli.cli.util.UnifiedRuntimeRequirementReportFields;
import tech.kayys.aqli.cli.util.UnifiedRuntimeRequirementReports;
import tech.kayys.aqli.cli.util.UnifiedRuntimeRequirementResolver;
import tech.kayys.aqli.plugin.core.ExtensionAvailability;
import tech.kayys.aqli.plugin.core.ExtensionAvailabilityContractReport;
import tech.kayys.aqli.plugin.core.ExtensionAvailabilityContractViolation;
import tech.kayys.aqli.plugin.core.ExtensionAvailabilityRegistry;
import tech.kayys.aqli.plugin.kernel.KernelPlatform;
import tech.kayys.aqli.plugin.kernel.KernelPlatformDetector;
import tech.kayys.aqli.plugin.runner.RunnerPlugin;
import tech.kayys.aqli.plugin.runner.RunnerPluginManager;
import tech.kayys.aqli.sdk.core.AqliSdk;
import tech.kayys.aljabr.spi.model.ModelFamilyCapabilityMatrixEntry;
import tech.kayys.aljabr.spi.model.ModelFamilyContractViolation;
import tech.kayys.aljabr.spi.model.ModelFamilyPlugin;
import tech.kayys.aljabr.spi.model.ModelFamilyPluginRegistry;
import tech.kayys.aljabr.spi.model.ModelFamilyRuntimeCompatibility;
import tech.kayys.aljabr.spi.model.ModelFamilyRuntimeCompatibilitySummary;
import tech.kayys.aljabr.spi.model.ModelFamilyRuntimeManifest;
import tech.kayys.aljabr.spi.model.ModelFamilyUnifiedRuntimeRequirement;
import tech.kayys.aljabr.spi.model.ModelFamilySupportReport;
import tech.kayys.aqli.spi.multimodal.UnifiedRuntimeManifest;
import tech.kayys.aqli.spi.multimodal.UnifiedRuntimeManifestViolation;
import tech.kayys.aqli.spi.multimodal.UnifiedRuntimeRegistry;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * Shared constants, extension definitions, and snapshot records for ExtensionsCommand.
 */
public final class ExtensionsModels {

    private ExtensionsModels() {
    }

    public static final ObjectMapper JSON = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    public static final int JSON_SCHEMA_VERSION = 1;

    public record ExtensionDef(String type, String name, String profile, String markerClass, String providerId) {
    }

    public record PluginDoctorSnapshot(
            ModelFamilyBundleManifest manifest,
            ModelFamilyPluginRegistry modelFamilyRegistry,
            Map<String, ModelFamilyPlugin> modelFamilies,
            ExtensionAvailabilityRegistry extensionRegistry,
            List<ExtensionAvailability> extensions,
            ExtensionAvailabilityGate extensionGate,
            ModelFamilyBundleGate modelFamilyGate,
            PluginGates pluginGates,
            PluginAvailabilityChecker.ModelFamilyBundleAvailability bundleAvailability,
            ModelFamilyRuntimeCompatibilitySummary directSafetensorSummary,
            Map<String, Object> routeBenchmarkCache,
            UnifiedRuntimeRegistry unifiedRuntimeRegistry,
            List<UnifiedRuntimeRequirementCompatibility> unifiedRuntimeRequirementCompatibility,
            ExternalPluginClasspath.PluginDirectoryInspection pluginDirectoryInspection) {
    }

    public static final List<ExtensionDef> EXTENSIONS = List.of(
            // Local runtimes
            new ExtensionDef("runtime", "GGUF", "base", "tech.kayys.aqli.inference.llamacpp.LlamaCppProvider", "gguf"),
            new ExtensionDef("runtime", "ONNX", "base", "tech.kayys.aqli.onnx.runner.OnnxRuntimeRunner", "onnx"),
            new ExtensionDef("runtime", "SafeTensor", "base",
                    "tech.kayys.aqli.safetensor.engine.warmup.SafetensorProvider", "safetensor"),
            new ExtensionDef("runtime", "LibTorch", "experimental",
                    "tech.kayys.aqli.inference.libtorch.LibTorchProvider", "libtorch"),
            new ExtensionDef("runtime", "LiteRT", "optional",
                    "tech.kayys.aqli.provider.litert.LiteRTProvider", "litert"),
            new ExtensionDef("runtime", "TensorRT", "optional",
                    "tech.kayys.aqli.inference.tensorrt.TensorRTProvider", "tensorrt"),

            // Cloud providers
            new ExtensionDef("cloud", "Gemini", "ext-cloud-gemini",
                    "tech.kayys.aqli.provider.gemini.GeminiProvider", "gemini"),
            new ExtensionDef("cloud", "Cerebras", "ext-cloud-cerebras",
                    "tech.kayys.aqli.provider.cerebras.CerebrasProvider", "cerebras"),
            new ExtensionDef("cloud", "Mistral", "ext-cloud-mistral",
                    "tech.kayys.aqli.provider.mistral.MistralProvider", "mistral"),
            new ExtensionDef("cloud", "OpenAI", "optional",
                    "tech.kayys.aqli.provider.openai.OpenAiProvider", "openai"),
            new ExtensionDef("cloud", "Anthropic", "optional",
                    "tech.kayys.aqli.provider.anthropic.AnthropicProvider", "anthropic"),

            // Tool/integration providers
            new ExtensionDef("tool", "MCP", "base",
                    "tech.kayys.aqli.provider.mcp.McpProvider", "mcp"));

    public static final String RESET = "\u001B[0m";
    public static final String GREEN = "\u001B[32m";
    public static final String YELLOW = "\u001B[33m";
    public static final String CYAN = "\u001B[36m";
    public static final String DIM = "\u001B[2m";
    public static final String BOLD = "\u001B[1m";
}
