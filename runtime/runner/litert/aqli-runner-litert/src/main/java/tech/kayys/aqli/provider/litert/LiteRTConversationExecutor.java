package tech.kayys.aqli.provider.litert;

import com.google.ai.edge.litertlm.Contents;
import com.google.ai.edge.litertlm.Conversation;
import com.google.ai.edge.litertlm.ConversationConfig;
import com.google.ai.edge.litertlm.Engine;
import com.google.ai.edge.litertlm.SamplerConfig;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Owns the lifecycle of one official LiteRT-LM conversation.
 *
 * <p>Callers supply prompt policy, sampling parameters, timeout, token limit,
 * and output handling. This class owns conversation creation, asynchronous
 * message completion, cancellation, error propagation, and cleanup.</p>
 */
public final class LiteRTConversationExecutor {
    private LiteRTConversationExecutor() {
    }

    public static Result execute(
            Engine engine,
            String prompt,
            int topK,
            double topP,
            double temperature,
            int maxTokens,
            Duration timeout,
            String timeoutMessage,
            Consumer<String> output) throws Exception {
        if (engine == null) {
            throw new IllegalArgumentException("LiteRT engine is required");
        }
        if (timeout == null || timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("Conversation timeout must be positive");
        }

        SamplerConfig sampler = new SamplerConfig(
                Math.max(1, topK),
                Math.max(0.0d, Math.min(1.0d, topP)),
                Math.max(0.0d, temperature),
                0);
        ConversationConfig config = new ConversationConfig(
                null, List.of(), List.of(), sampler, false, null, Map.of());

        try (Conversation conversation = engine.createConversation(config)) {
            long conversationReadyNanos = System.nanoTime();
            AtomicInteger streamUpdates = new AtomicInteger();
            AtomicLong firstChunkNanos = new AtomicLong();
            LiteRTTokenStreamLimiter limiter = new LiteRTTokenStreamLimiter(maxTokens);

            LiteRTStreamLifecycle.execute(
                    conversation,
                    Contents.Companion.of(prompt),
                    Math.max(1, maxTokens),
                    timeout,
                    timeoutMessage,
                    limiter::atLimit,
                    message -> {
                        String content = message == null ? "" : message.toString();
                        if (content.isEmpty()) {
                            return;
                        }
                        streamUpdates.incrementAndGet();
                        firstChunkNanos.compareAndSet(0L, System.nanoTime());
                        String delta = limiter.offer(content);
                        if (!delta.isEmpty() && output != null) {
                            output.accept(delta);
                        }
                    });
            return new Result(streamUpdates.get(), limiter.emittedTokenCount(),
                    conversationReadyNanos, firstChunkNanos.get());
        }
    }

    private static void cancelConversation(Conversation conversation, Throwable primaryFailure) {
        try {
            conversation.cancelProcess();
        } catch (Throwable cancellationFailure) {
            if (primaryFailure != null && cancellationFailure != primaryFailure) {
                primaryFailure.addSuppressed(cancellationFailure);
            }
        }
    }

    private static void cancelConversation(
            Conversation conversation,
            AtomicReference<Throwable> error,
            CountDownLatch done) {
        try {
            conversation.cancelProcess();
        } catch (Throwable cancellationFailure) {
            error.compareAndSet(null, cancellationFailure);
            done.countDown();
        }
    }

    public record Result(int streamUpdates, int outputTokens, long conversationReadyNanos, long firstChunkNanos) {
    }
}
