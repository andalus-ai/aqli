package tech.kayys.aqli.provider.litert;

import com.google.ai.edge.litertlm.Contents;
import com.google.ai.edge.litertlm.Conversation;
import com.google.ai.edge.litertlm.ConversationConfig;
import com.google.ai.edge.litertlm.Engine;
import com.google.ai.edge.litertlm.MessageCallback;
import com.google.ai.edge.litertlm.SamplerConfig;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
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
            CountDownLatch done = new CountDownLatch(1);
            AtomicBoolean cancellationRequested = new AtomicBoolean();
            AtomicBoolean completed = new AtomicBoolean();
            AtomicInteger streamUpdates = new AtomicInteger();
            AtomicLong firstChunkNanos = new AtomicLong();
            AtomicReference<Throwable> error = new AtomicReference<>();
            LiteRTTokenStreamLimiter limiter = new LiteRTTokenStreamLimiter(maxTokens);

            // Keep a strong reference until the native operation reaches a terminal callback.
            // LiteRT-LM 0.21.0 fixes callback-lifetime crashes in the JVM/native boundary.
            MessageCallback callback = new MessageCallback() {
                @Override
                public void onMessage(com.google.ai.edge.litertlm.Message message) {
                    if (cancellationRequested.get() || completed.get()) {
                        return;
                    }
                    try {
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
                        if (limiter.atLimit() && cancellationRequested.compareAndSet(false, true)) {
                            // Keep the callback strongly reachable until LiteRT-LM reports the
                            // cancellation terminal event; do not close the conversation early.
                            cancelConversation(conversation, error, done);
                        }
                    } catch (Throwable callbackFailure) {
                        error.compareAndSet(null, callbackFailure);
                        if (cancellationRequested.compareAndSet(false, true)) {
                            cancelConversation(conversation, error, done);
                        } else {
                            done.countDown();
                        }
                    }
                }

                @Override
                public void onDone() {
                    if (completed.compareAndSet(false, true)) {
                        done.countDown();
                    }
                }

                @Override
                public void onError(Throwable throwable) {
                    if (!cancellationRequested.get()
                            && completed.compareAndSet(false, true)
                            && throwable != null) {
                        error.compareAndSet(null, throwable);
                    }
                    done.countDown();
                }
            };

            // Use the current callback API, not deprecated sendMessageAsync. The native
            // maxOutputToken limit complements the output limiter, which remains a final
            // guard on what AQLI emits to callers.
            conversation.sendMessageStream(
                    Contents.Companion.of(prompt),
                    callback,
                    Map.of(),
                    null,
                    null,
                    null,
                    Math.max(1, maxTokens));

            try {
                if (!done.await(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                    cancellationRequested.set(true);
                    IllegalStateException timeoutFailure = new IllegalStateException(
                            timeoutMessage == null || timeoutMessage.isBlank()
                                    ? "LiteRT-LM conversation timed out"
                                    : timeoutMessage);
                    cancelConversation(conversation, timeoutFailure);
                    // Cancellation is asynchronous. Give the native callback a bounded window
                    // to drain before try-with-resources closes the conversation.
                    try {
                        done.await(2, TimeUnit.SECONDS);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        timeoutFailure.addSuppressed(interrupted);
                    }
                    throw timeoutFailure;
                }
            } catch (InterruptedException interrupted) {
                cancellationRequested.set(true);
                cancelConversation(conversation, interrupted);
                try {
                    done.await(2, TimeUnit.SECONDS);
                } catch (InterruptedException cancellationInterrupted) {
                    interrupted.addSuppressed(cancellationInterrupted);
                }
                Thread.currentThread().interrupt();
                throw interrupted;
            }

            if (error.get() != null) {
                throw new IllegalStateException("LiteRT-LM conversation failed", error.get());
            }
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
