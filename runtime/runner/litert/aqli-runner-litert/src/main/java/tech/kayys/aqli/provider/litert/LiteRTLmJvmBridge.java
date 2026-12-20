package tech.kayys.aqli.provider.litert;

import com.google.ai.edge.litertlm.Backend;
import com.google.ai.edge.litertlm.Contents;
import com.google.ai.edge.litertlm.Conversation;
import com.google.ai.edge.litertlm.ConversationConfig;
import com.google.ai.edge.litertlm.Engine;
import com.google.ai.edge.litertlm.EngineConfig;
import com.google.ai.edge.litertlm.ExperimentalFlags;
import com.google.ai.edge.litertlm.LogSeverity;
import com.google.ai.edge.litertlm.MessageCallback;
import com.google.ai.edge.litertlm.SamplerConfig;
import tech.kayys.aqli.spi.Message;
import tech.kayys.aqli.spi.inference.InferenceRequest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Typed adapter for Google's official LiteRT-LM JVM engine.
 *
 * <p>The official JVM API owns model loading, KV cache, prompt templating,
 * backend selection, and streaming. The raw TFLite/FFM runner remains a
 * separate path for non-LiteRT-LM artifacts.</p>
 */
final class LiteRTLmJvmBridge implements AutoCloseable {

    static final String ENABLE_PROPERTY = "aqli.litert.enable_official_litertlm_jvm_bridge";
    static final String BACKEND_PROPERTY = "aqli.litert.lm_jvm_bridge.backend";
    static final String CACHE_DIR_PROPERTY = "aqli.litert.lm_jvm_bridge.cache_dir";
    static final String TIMEOUT_SECONDS_PROPERTY = "aqli.litert.lm_jvm_bridge.timeout_seconds";
    static final String MAX_NUM_TOKENS_PROPERTY = "aqli.litert.lm_jvm_bridge.max_num_tokens";
    static final String NORMALIZE_SHORT_QUESTIONS_PROPERTY =
            "aqli.litert.lm_jvm_bridge.normalize_short_questions";
    static final String ENABLE_SPECULATIVE_DECODING_PROPERTY =
            "aqli.litert.lm_jvm_bridge.enable_speculative_decoding";
    private static final int DEFAULT_GEMMA4_MAX_NUM_TOKENS = 2048;
    private static final Pattern BARE_QUESTION_PATTERN = Pattern.compile(
            "(?i)^(who|what|where|when|why|how|which|whom|whose|is|are|was|were|do|does|did|can|could|should|would|will|may|might)\\b.*[^.?!]$");
    private static final String SHORT_QUESTION_INSTRUCTION =
            "Answer directly and concisely in one or two sentences. Do not ask a clarification question. "
                    + "If a term is ambiguous, answer the most common meaning first and mention common alternatives briefly.\\n"
                    + "Question: ";

    private static final org.slf4j.Logger log =
            org.slf4j.LoggerFactory.getLogger(LiteRTLmJvmBridge.class);

    private final Path modelPath;
    private final LiteRTTokenizer tokenizer;
    private final boolean useGpu;
    private final int numThreads;

    private Engine engine;
    private boolean initialized;

    LiteRTLmJvmBridge(Path modelPath, LiteRTTokenizer tokenizer, boolean useGpu, int numThreads) {
        this.modelPath = modelPath;
        this.tokenizer = tokenizer;
        this.useGpu = useGpu;
        this.numThreads = numThreads;
    }

    static boolean enabled() {
        return !"false".equalsIgnoreCase(System.getProperty(ENABLE_PROPERTY, "true"));
    }

    static boolean available() {
        if (!enabled()) {
            return false;
        }
        try {
            // The artifact is optional at runtime but a compile-time API dependency.
            return Engine.class != null;
        } catch (LinkageError unavailableRuntime) {
            return false;
        }
    }

    static String backendName(boolean useGpu) {
        String configured = System.getProperty(BACKEND_PROPERTY);
        if (configured == null || configured.isBlank()) {
            return useGpu ? "GPU" : "CPU";
        }
        String normalized = configured.trim().toUpperCase(Locale.ROOT);
        return normalized.equals("METAL") ? "GPU" : normalized;
    }

    static String promptForModel(String prompt) {
        if (prompt == null || !shortQuestionNormalizationEnabled()) {
            return prompt == null ? "" : prompt;
        }
        String stripped = prompt.strip();
        if (stripped.isEmpty() || !BARE_QUESTION_PATTERN.matcher(stripped).matches()) {
            return prompt;
        }
        return SHORT_QUESTION_INSTRUCTION + Character.toUpperCase(stripped.charAt(0))
                + stripped.substring(1) + "?";
    }

    static boolean shortQuestionNormalizationEnabled() {
        String configured = System.getProperty(NORMALIZE_SHORT_QUESTIONS_PROPERTY);
        return configured == null || configured.isBlank() || Boolean.parseBoolean(configured);
    }

    static Duration timeout() {
        String configured = System.getProperty(TIMEOUT_SECONDS_PROPERTY);
        if (configured == null || configured.isBlank()) {
            return Duration.ofSeconds(180);
        }
        try {
            return Duration.ofSeconds(Math.max(5, Long.parseLong(configured.trim())));
        } catch (NumberFormatException e) {
            log.warn("Ignoring invalid {} value '{}'; using 180 seconds", TIMEOUT_SECONDS_PROPERTY, configured);
            return Duration.ofSeconds(180);
        }
    }

    static Path cacheDir() {
        String configured = System.getProperty(CACHE_DIR_PROPERTY);
        if (configured != null && !configured.isBlank()) {
            return Path.of(configured.trim());
        }
        return Path.of(System.getProperty("user.home"), ".aqli", "cache", "litert-lm-jvm");
    }

    static Integer maxNumTokens(Path modelPath) {
        String configured = System.getProperty(MAX_NUM_TOKENS_PROPERTY);
        if (configured == null || configured.isBlank() || "auto".equalsIgnoreCase(configured.trim())) {
            return looksLikeGemma4(modelPath) ? DEFAULT_GEMMA4_MAX_NUM_TOKENS : null;
        }
        String normalized = configured.trim().toLowerCase(Locale.ROOT);
        if ("model".equals(normalized) || "default".equals(normalized) || "none".equals(normalized)) {
            return null;
        }
        try {
            int value = Integer.parseInt(normalized);
            return value > 0 ? value : null;
        } catch (NumberFormatException e) {
            log.warn("Ignoring invalid {} value '{}'; using {}", MAX_NUM_TOKENS_PROPERTY, configured,
                    looksLikeGemma4(modelPath) ? DEFAULT_GEMMA4_MAX_NUM_TOKENS : "model default");
            return looksLikeGemma4(modelPath) ? DEFAULT_GEMMA4_MAX_NUM_TOKENS : null;
        }
    }

    static Boolean speculativeDecodingPreference(boolean useGpu, Path modelPath) {
        String configured = System.getProperty(ENABLE_SPECULATIVE_DECODING_PROPERTY);
        if (configured != null && !configured.isBlank()) {
            String normalized = configured.trim().toLowerCase(Locale.ROOT);
            if ("default".equals(normalized) || "auto".equals(normalized)) {
                return useGpu && looksLikeGemma4(modelPath) ? Boolean.TRUE : null;
            }
            return Boolean.parseBoolean(normalized);
        }
        return useGpu && looksLikeGemma4(modelPath) ? Boolean.TRUE : null;
    }

    synchronized void initialize() {
        if (initialized) {
            return;
        }
        Boolean speculative = speculativeDecodingPreference(useGpu, modelPath);
        try {
            initializeEngine(speculative);
        } catch (Exception firstFailure) {
            closeQuietly();
            if (!Boolean.TRUE.equals(speculative)) {
                throw new IllegalStateException("official LiteRT-LM JVM engine init failed: "
                        + rootMessage(firstFailure), firstFailure);
            }
            log.warn("Official LiteRT-LM JVM engine failed with speculative decoding enabled; retrying without MTP: {}",
                    rootMessage(firstFailure));
            try {
                initializeEngine(Boolean.FALSE);
            } catch (Exception secondFailure) {
                closeQuietly();
                throw new IllegalStateException("official LiteRT-LM JVM engine init failed: "
                        + rootMessage(secondFailure), secondFailure);
            }
        }
        initialized = true;
    }

    void generate(InferenceRequest request, Consumer<String> tokenCallback) {
        generate(request, tokenCallback, () -> false);
    }

    void generate(InferenceRequest request, Consumer<String> tokenCallback, BooleanSupplier cancelled) {
        if (cancelled.getAsBoolean()) {
            return;
        }
        if (!initialized || engine == null) {
            throw new IllegalStateException("official LiteRT-LM JVM bridge is not initialized");
        }
        try (Conversation conversation = createConversation(request)) {
            streamGenerate(conversation, extractPrompt(request), Math.max(1, request.getMaxTokens()),
                    tokenCallback, cancelled);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("official LiteRT-LM JVM bridge interrupted", interrupted);
        } catch (Exception failure) {
            throw new IllegalStateException("official LiteRT-LM JVM bridge failed: "
                    + rootMessage(failure), failure);
        }
    }

    private void initializeEngine(Boolean speculativeDecoding) throws Exception {
        Files.createDirectories(cacheDir());
        Engine.Companion.setNativeMinLogSeverity(LogSeverity.ERROR);
        ExperimentalFlags.INSTANCE.setEnableSpeculativeDecoding(speculativeDecoding);

        Backend backend = createBackend();
        Integer maxTokens = maxNumTokens(modelPath);
        EngineConfig config = new EngineConfig(
                modelPath.toAbsolutePath().toString(),
                backend,
                null,
                null,
                maxTokens,
                null,
                cacheDir().toAbsolutePath().toString());
        Engine candidate = new Engine(config);
        try {
            candidate.initialize();
            engine = candidate;
        } catch (Exception | LinkageError failure) {
            try {
                candidate.close();
            } catch (Throwable closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
        log.info("Using official LiteRT-LM JVM engine for {} (backend={}, speculativeDecoding={}, maxNumTokens={}).",
                modelPath.getFileName(), backendName(useGpu),
                speculativeDecoding == null ? "model-default" : speculativeDecoding,
                maxTokens == null ? "model-default" : maxTokens);
    }

    private Backend createBackend() {
        String backend = backendName(useGpu);
        return switch (backend) {
            case "GPU" -> new Backend.GPU();
            case "NPU" -> new Backend.NPU("");
            case "CPU" -> new Backend.CPU(numThreads > 0 ? numThreads : null, null);
            default -> {
                log.warn("Unsupported {} value '{}'; using {}", BACKEND_PROPERTY, backend, useGpu ? "GPU" : "CPU");
                yield useGpu ? new Backend.GPU()
                        : new Backend.CPU(numThreads > 0 ? numThreads : null, null);
            }
        };
    }

    private Conversation createConversation(InferenceRequest request) {
        SamplerConfig sampler = new SamplerConfig(
                Math.max(1, request.getTopK()),
                Math.max(0.0d, Math.min(1.0d, request.getTopP())),
                Math.max(0.0d, request.getTemperature()),
                0);
        ConversationConfig config = new ConversationConfig(
                null, List.of(), List.of(), sampler, true, null, Map.of());
        return engine.createConversation(config);
    }

    private void streamGenerate(
            Conversation conversation,
            String prompt,
            int maxTokens,
            Consumer<String> tokenCallback,
            BooleanSupplier cancelled) throws InterruptedException {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        AtomicBoolean cancellationRequested = new AtomicBoolean();
        AtomicBoolean cancelledForLimit = new AtomicBoolean();
        StringBuilder accumulated = new StringBuilder();
        StringBuilder emitted = new StringBuilder();
        ApproximateTokenStreamLimiter approximateLimiter = tokenizer == null
                ? new ApproximateTokenStreamLimiter(maxTokens) : null;

        // A strong local reference is retained until the terminal callback or bounded cancellation drain.
        MessageCallback callback = new MessageCallback() {
            @Override
            public void onMessage(com.google.ai.edge.litertlm.Message message) {
                if (cancellationRequested.get() || cancelled.getAsBoolean()) {
                    requestCancellation(conversation, cancellationRequested, error, done);
                    return;
                }
                try {
                    String chunk = message == null ? "" : message.toString();
                    emitLimitedChunk(conversation, chunk, maxTokens, accumulated, emitted,
                            approximateLimiter, cancelledForLimit, cancellationRequested, error, done, tokenCallback);
                } catch (Throwable callbackFailure) {
                    error.compareAndSet(null, callbackFailure);
                    requestCancellation(conversation, cancellationRequested, error, done);
                }
            }

            @Override
            public void onDone() {
                done.countDown();
            }

            @Override
            public void onError(Throwable throwable) {
                if (!cancellationRequested.get() && throwable != null) {
                    error.compareAndSet(null, throwable);
                }
                done.countDown();
            }
        };

        if (cancelled.getAsBoolean()) {
            return;
        }
        conversation.sendMessageStream(
                Contents.Companion.of(promptForModel(prompt)),
                callback,
                Map.of(),
                null,
                null,
                null,
                maxTokens);

        long deadline = System.nanoTime() + timeout().toNanos();
        try {
            while (!done.await(50, TimeUnit.MILLISECONDS)) {
                if (cancelled.getAsBoolean()) {
                    requestCancellation(conversation, cancellationRequested, error, done);
                }
                if (System.nanoTime() >= deadline) {
                    IllegalStateException timeoutFailure = new IllegalStateException(
                            "official LiteRT-LM JVM bridge timed out after " + timeout().toSeconds() + "s");
                    requestCancellation(conversation, cancellationRequested, error, done);
                    awaitCancellationDrain(done, timeoutFailure);
                    throw timeoutFailure;
                }
            }
        } catch (InterruptedException interrupted) {
            requestCancellation(conversation, cancellationRequested, error, done);
            try {
                done.await(2, TimeUnit.SECONDS);
            } catch (InterruptedException drainInterrupted) {
                interrupted.addSuppressed(drainInterrupted);
            }
            Thread.currentThread().interrupt();
            throw interrupted;
        }

        Throwable failure = error.get();
        if (failure != null && !cancelledForLimit.get() && !cancelled.getAsBoolean()) {
            throw new IllegalStateException(rootMessage(failure), failure);
        }
    }

    private void emitLimitedChunk(
            Conversation conversation,
            String chunk,
            int maxTokens,
            StringBuilder accumulated,
            StringBuilder emitted,
            ApproximateTokenStreamLimiter approximateLimiter,
            AtomicBoolean cancelledForLimit,
            AtomicBoolean cancellationRequested,
            AtomicReference<Throwable> error,
            CountDownLatch done,
            Consumer<String> tokenCallback) {
        if (chunk == null || chunk.isEmpty() || cancelledForLimit.get() || cancellationRequested.get()) {
            return;
        }
        if (approximateLimiter != null) {
            String delta = approximateLimiter.offer(chunk);
            if (!delta.isEmpty() && tokenCallback != null) {
                tokenCallback.accept(delta);
            }
            if (approximateLimiter.atLimit()) {
                cancelledForLimit.set(true);
                requestCancellation(conversation, cancellationRequested, error, done);
            }
            return;
        }
        accumulated.append(chunk);
        String limited = limitToMaxTokens(accumulated.toString(), maxTokens);
        if (limited.length() > emitted.length()) {
            String delta = limited.substring(emitted.length());
            if (!delta.isEmpty() && tokenCallback != null) {
                tokenCallback.accept(delta);
            }
            emitted.setLength(0);
            emitted.append(limited);
        }
        if (atMaxTokens(accumulated.toString(), maxTokens)) {
            cancelledForLimit.set(true);
            requestCancellation(conversation, cancellationRequested, error, done);
        }
    }

    private static void requestCancellation(
            Conversation conversation,
            AtomicBoolean cancellationRequested,
            AtomicReference<Throwable> error,
            CountDownLatch done) {
        if (!cancellationRequested.compareAndSet(false, true)) {
            return;
        }
        try {
            conversation.cancelProcess();
        } catch (Throwable cancellationFailure) {
            error.compareAndSet(null, cancellationFailure);
            done.countDown();
        }
    }

    private static void awaitCancellationDrain(CountDownLatch done, Throwable primaryFailure)
            throws InterruptedException {
        try {
            if (!done.await(2, TimeUnit.SECONDS)) {
                primaryFailure.addSuppressed(new IllegalStateException(
                        "LiteRT-LM did not report a terminal callback within the cancellation drain window"));
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            primaryFailure.addSuppressed(interrupted);
            throw interrupted;
        }
    }

    private String limitToMaxTokens(String text, int maxTokens) {
        if (text == null || text.isEmpty() || maxTokens <= 0) {
            return text == null ? "" : text;
        }
        if (tokenizer != null) {
            int[] tokens = tokenizer.encode(text);
            if (tokens.length <= maxTokens) {
                return text;
            }
            return tokenizer.decode(Arrays.copyOf(tokens, maxTokens));
        }
        return limitByApproximateTokens(text, maxTokens);
    }

    private boolean atMaxTokens(String text, int maxTokens) {
        if (text == null || text.isEmpty() || maxTokens <= 0) {
            return false;
        }
        return tokenizer != null
                ? tokenizer.encode(text).length >= maxTokens
                : approximateTokenCount(text) >= maxTokens;
    }

    private static int approximateTokenCount(String text) {
        int tokens = 0;
        boolean inToken = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (Character.isWhitespace(ch)) {
                inToken = false;
            } else if (!inToken) {
                tokens++;
                inToken = true;
            }
        }
        return tokens;
    }

    private static String limitByApproximateTokens(String text, int maxTokens) {
        int tokens = 0;
        boolean inToken = false;
        int end = text.length();
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (Character.isWhitespace(ch)) {
                inToken = false;
            } else if (!inToken) {
                tokens++;
                inToken = true;
                if (tokens > maxTokens) {
                    end = i;
                    break;
                }
            }
        }
        return text.substring(0, end).stripTrailing();
    }

    static final class ApproximateTokenStreamLimiter {
        private final int maxTokens;
        private final StringBuilder pendingWhitespace = new StringBuilder();
        private int emittedTokenCount;
        private boolean inToken;
        private boolean atLimit;

        ApproximateTokenStreamLimiter(int maxTokens) {
            this.maxTokens = Math.max(1, maxTokens);
        }

        String offer(String chunk) {
            if (chunk == null || chunk.isEmpty() || atLimit) {
                return "";
            }
            StringBuilder delta = new StringBuilder(chunk.length());
            for (int i = 0; i < chunk.length(); i++) {
                char ch = chunk.charAt(i);
                if (Character.isWhitespace(ch)) {
                    pendingWhitespace.append(ch);
                    inToken = false;
                    continue;
                }
                if (!inToken) {
                    if (emittedTokenCount + 1 > maxTokens) {
                        pendingWhitespace.setLength(0);
                        atLimit = true;
                        break;
                    }
                    emittedTokenCount++;
                    inToken = true;
                }
                if (pendingWhitespace.length() > 0) {
                    delta.append(pendingWhitespace);
                    pendingWhitespace.setLength(0);
                }
                delta.append(ch);
            }
            return delta.toString();
        }

        boolean atLimit() {
            return atLimit;
        }

        int emittedTokenCount() {
            return emittedTokenCount;
        }
    }

    private static boolean looksLikeGemma4(Path path) {
        if (path == null || path.getFileName() == null) {
            return false;
        }
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.contains("gemma-4") || name.contains("gemma4");
    }

    private static String extractPrompt(InferenceRequest request) {
        String prompt = request.getPrompt();
        if (prompt != null && !prompt.isBlank()) {
            return prompt;
        }
        List<Message> messages = request.getMessages();
        if (messages == null || messages.isEmpty()) {
            return "";
        }
        List<String> parts = new ArrayList<>(messages.size());
        for (Message message : messages) {
            if (message.getContent() != null && !message.getContent().isBlank()) {
                parts.add(message.getRole().name().toLowerCase(Locale.ROOT) + ": " + message.getContent());
            }
        }
        return String.join("\\n", parts);
    }

    private static String rootMessage(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null || message.isBlank() ? current.getClass().getSimpleName() : message;
    }

    private void closeQuietly() {
        try {
            close();
        } catch (Exception ignored) {
            // Best effort during initialization fallback.
        }
    }

    @Override
    public synchronized void close() {
        if (engine != null) {
            try {
                engine.close();
            } catch (Exception closeFailure) {
                log.debug("Ignoring LiteRT-LM engine close failure: {}", rootMessage(closeFailure));
            } finally {
                engine = null;
                initialized = false;
            }
        }
    }
}
