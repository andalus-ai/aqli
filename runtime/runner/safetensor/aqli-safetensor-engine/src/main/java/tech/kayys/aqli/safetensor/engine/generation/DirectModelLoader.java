/*
 * Aqli Inference Engine - SafeTensor Module
 * Copyright (c) 2026 Kayys.tech
 * SPDX-License-Identifier: Apache-2.0
 */
package tech.kayys.aqli.safetensor.engine.generation;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.jboss.logging.Logger;
import tech.kayys.aljabr.spi.model.ModelFamilyPluginRegistry;
import tech.kayys.aljabr.spi.model.ModelArchitecture;
import tech.kayys.aljabr.spi.model.ModelFamilyPlugin;
import tech.kayys.aljabr.safetensor.core.tensor.AccelTensor;

import tech.kayys.aljabr.safetensor.loader.SafetensorLoaderFacade;
import tech.kayys.aljabr.safetensor.loader.SafetensorShardLoader.SafetensorShardSession;
import tech.kayys.aljabr.safetensor.bridge.AccelWeightBridge;
import tech.kayys.aljabr.spi.model.ModelConfig;
import tech.kayys.aljabr.spi.model.ModelRuntimeTraits;
import tech.kayys.aljabr.spi.tokenizer.TokenizerFactory;
import tech.kayys.aljabr.spi.tokenizer.Tokenizer;
import tech.kayys.aqli.safetensor.engine.route.DirectSafetensorRoutePolicy;

import java.io.IOException;
import java.lang.foreign.Arena;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Builds a direct loaded model from model files and engine services.
 */
final class DirectModelLoader {
    private static final Logger LOG = Logger.getLogger(DirectModelLoader.class);

    private final Supplier<SafetensorLoaderFacade> safetensorLoader;
    private final Supplier<AccelWeightBridge> weightBridge;
    private final Supplier<ObjectMapper> objectMapper;
    private final Supplier<InferenceQuantizer> quantizationEngine;
    private final Supplier<ModelFamilyPluginRegistry> architectureRegistry;

    DirectModelLoader(Supplier<SafetensorLoaderFacade> safetensorLoader,
            Supplier<AccelWeightBridge> weightBridge,
            Supplier<ObjectMapper> objectMapper,
            Supplier<InferenceQuantizer> quantizationEngine,
            Supplier<ModelFamilyPluginRegistry> architectureRegistry) {
        this.safetensorLoader = Objects.requireNonNull(safetensorLoader, "safetensorLoader");
        this.weightBridge = Objects.requireNonNull(weightBridge, "weightBridge");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
        this.quantizationEngine = Objects.requireNonNull(quantizationEngine, "quantizationEngine");
        this.architectureRegistry = Objects.requireNonNull(architectureRegistry, "architectureRegistry");
    }

    DirectInferenceEngine.LoadedModel load(Path modelPath, InferenceQuantizer.QuantStrategy quantStrategy) {
        InferenceQuantizer.QuantStrategy effectiveQuantStrategy = normalizeQuantStrategy(quantStrategy);

        Arena weightArena = Arena.ofAuto();
        ModelConfig config = loadConfig(modelPath);
        ModelArchitecture architecture = null;
        String archName = config.primaryArchitecture();
        String modelType = config.modelType();
        ModelFamilyPlugin plugin = architectureRegistry.get().all().stream()
                .filter(p -> p.architectureAdapters().stream().anyMatch(a ->
                        (archName != null && a.supportedArchClassNames().contains(archName))
                                || (modelType != null && a.supportedModelTypes().contains(modelType))))
                .findFirst().orElse(null);
        if (plugin != null) {
            architecture = plugin.architectureAdapters().stream()
                    .filter(a -> (archName != null && a.supportedArchClassNames().contains(archName))
                            || (modelType != null && a.supportedModelTypes().contains(modelType)))
                    .findFirst().orElse(null);
        }
        if (architecture == null) {
            throw new UnsupportedOperationException(DirectSafetensorRoutePolicy.architectureDeclineReason(config));
        }
        ModelRuntimeTraits runtimeTraits = plugin != null ? plugin.runtimeTraits(config) : ModelRuntimeTraits.fallbackFromConfig(config);
        WeightLoadResult weightLoadResult = loadWeights(modelPath, effectiveQuantStrategy, config, runtimeTraits);
        Map<String, AccelTensor> weights = weightLoadResult.weights();
        Tokenizer tokenizer = loadTokenizerWithContext(modelPath);
        String key = modelKey(modelPath, effectiveQuantStrategy);

        return new DirectInferenceEngine.LoadedModel(modelPath, weights, tokenizer, key,
                effectiveQuantStrategy != InferenceQuantizer.QuantStrategy.NONE, effectiveQuantStrategy,
                weightLoadResult.quantCacheState(), weightLoadResult.quantCachePath(),
                config, architecture, runtimeTraits, weightArena, weightLoadResult.session());
    }

    static InferenceQuantizer.QuantStrategy normalizeQuantStrategy(InferenceQuantizer.QuantStrategy quantStrategy) {
        return quantStrategy == null ? InferenceQuantizer.QuantStrategy.NONE : quantStrategy;
    }

    static String modelKey(Path modelPath, InferenceQuantizer.QuantStrategy quantStrategy) {
        InferenceQuantizer.QuantStrategy effectiveQuantStrategy = normalizeQuantStrategy(quantStrategy);
        String baseName = modelPath.getFileName().toString();
        if (effectiveQuantStrategy == InferenceQuantizer.QuantStrategy.NONE) {
            return baseName;
        }
        return baseName + "#" + effectiveQuantStrategy.name().toLowerCase();
    }

    private WeightLoadResult loadWeights(Path modelPath, InferenceQuantizer.QuantStrategy quantStrategy,
            ModelConfig config, ModelRuntimeTraits runtimeTraits) {
        boolean debug = Boolean.getBoolean("aqli.debug");
        LOG.debugf("DirectInferenceEngine: opening weights from [%s]", modelPath);
        if (debug) {
            System.err.printf(java.util.Locale.ROOT, "[Aqli] Phase 1/4: Opening safetensor shards from %s...%n", modelPath.getFileName());
        }
        long t0 = System.currentTimeMillis();

        Map<String, AccelTensor> weights;
        SafetensorShardSession session = safetensorLoader.get().open(modelPath);
        AutoCloseable modelSession = session;
        try {
            if (debug) {
                System.err.printf(java.util.Locale.ROOT, "[Aqli] Phase 2/4: Bridging tensors (%.1fs)...%n", (System.currentTimeMillis() - t0) / 1000.0);
            }
            weights = weightBridge.get().bridgeAll(session);
            if (debug) {
                System.err.printf(java.util.Locale.ROOT, "[Aqli] Phase 2/4: Bridged %d tensors (%.1fs)%n", weights.size(), (System.currentTimeMillis() - t0) / 1000.0);
            }

            String quantCacheState = "off";
            Path quantCachePath = null;
            if (quantStrategy == InferenceQuantizer.QuantStrategy.NONE) {
                if (debug) {
                    System.err.printf(java.util.Locale.ROOT, "[Aqli] Phase 3/4: Applying Metal F16 weight cache (%.1fs)...%n", (System.currentTimeMillis() - t0) / 1000.0);
                }
                MetalF16WeightCache.CacheResult cacheResult = new MetalF16WeightCache(safetensorLoader.get(), weightBridge.get())
                        .maybeUse(modelPath, weights, config, runtimeTraits);
                weights = cacheResult.weights();
                if (cacheResult.cacheSession() != null) {
                    AutoCloseable prev = modelSession;
                    AutoCloseable cacheSess = cacheResult.cacheSession();
                    modelSession = () -> {
                        try {
                            prev.close();
                        } finally {
                            cacheSess.close();
                        }
                    };
                }
            } else {
                if (debug) {
                    System.err.printf(java.util.Locale.ROOT, "[Aqli] Phase 3/4: Quantizing weights with strategy=%s (%.1fs)...%n", quantStrategy, (System.currentTimeMillis() - t0) / 1000.0);
                }
                InferenceQuantizer.Result quantizationResult = quantizationEngine.get()
                        .quantizeWeightsForInferenceDetailed(modelPath, weights, quantStrategy);
                weights = quantizationResult.weights();
                quantCacheState = quantizationResult.cacheState();
                quantCachePath = quantizationResult.cachePath();
            }

            if (debug) {
                System.err.printf(java.util.Locale.ROOT, "[Aqli] Phase 4/4: Expanding weight aliases (%.1fs)...%n", (System.currentTimeMillis() - t0) / 1000.0);
            }
            WeightAliasExpander.applyCommonAliases(weights);
            if (debug) {
                System.err.printf(java.util.Locale.ROOT, "[Aqli] Model ready: %d weights total (%.1fs)%n", weights.size(), (System.currentTimeMillis() - t0) / 1000.0);
            }
            LOG.infof("DirectInferenceEngine: bridged %d tensors (Accelerate/FFM backend, strategy=%s)",
                    weights.size(), quantStrategy);
            return new WeightLoadResult(weights, quantCacheState, quantCachePath, modelSession);
        } catch (Exception e) {
            try {
                modelSession.close();
            } catch (Exception ignored) {
            }
            LOG.errorf("Failed to load weights from %s: %s", modelPath, e.getMessage());
            throw new IllegalStateException("Failed to load weights: " + e.getMessage(), e);
        }
    }

    private Tokenizer loadTokenizerWithContext(Path modelPath) {
        try {
            return loadTokenizer(modelPath);
        } catch (Exception e) {
            LOG.warnf("Failed to load tokenizer for [%s]", modelPath);
            throw new RuntimeException("Tokenizer loading failed", e);
        }
    }

    private Tokenizer loadTokenizer(Path modelPath) {
        try {
            return TokenizerFactory.load(modelPath, null);
        } catch (IOException e) {
            LOG.errorf(e, "Tokenizer loading failed for [%s]", modelPath);
            throw new RuntimeException("Tokenizer loading failed: " + e.getMessage(), e);
        }
    }

    private ModelConfig loadConfig(Path modelPath) {
        try {
            Path configDir = Files.isRegularFile(modelPath) ? modelPath.getParent() : modelPath;
            if (configDir != null) {
                return ModelConfig.fromDirectory(configDir, objectMapper.get());
            }
            return new ModelConfig();
        } catch (IOException e) {
            LOG.warnf(e, "DirectInferenceEngine: failed to read config.json near [%s]", modelPath);
            return new ModelConfig();
        }
    }

    private record WeightLoadResult(Map<String, AccelTensor> weights, String quantCacheState, Path quantCachePath, AutoCloseable session) {
    }
}
