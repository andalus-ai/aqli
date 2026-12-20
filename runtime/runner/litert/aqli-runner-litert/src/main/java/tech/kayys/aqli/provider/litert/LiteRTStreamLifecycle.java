package tech.kayys.aqli.provider.litert;

import com.google.ai.edge.litertlm.Contents;
import com.google.ai.edge.litertlm.Conversation;
import com.google.ai.edge.litertlm.Message;
import com.google.ai.edge.litertlm.MessageCallback;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Shared callback, cancellation, and cleanup policy for official LiteRT-LM streams.
 *
 * <p>Callers retain ownership of prompt/sampler policy and output accounting. This
 * class owns the native callback lifetime, cancellation requests, bounded draining,
 * timeout handling, and propagation of callback/native failures.</p>
 */
public final class LiteRTStreamLifecycle {
    private static final long POLL_MILLIS = 50L;
    private static final long CANCELLATION_DRAIN_SECONDS = 2L;

    private LiteRTStreamLifecycle() {
    }

    public static void execute(
            Conversation conversation,
            Contents contents,
            int maxOutputTokens,
            Duration timeout,
            String timeoutMessage,
            BooleanSupplier stopRequested,
            Consumer<Message> onMessage) throws InterruptedException {
        if (conversation == null || contents == null) {
            throw new IllegalArgumentException("Conversation and contents are required");
        }
        if (timeout == null || timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("Stream timeout must be positive");
        }
        if (stopRequested != null && stopRequested.getAsBoolean()) {
            return;
        }

        CountDownLatch terminal = new CountDownLatch(1);
        AtomicBoolean cancellationRequested = new AtomicBoolean();
        AtomicReference<Throwable> callbackFailure = new AtomicReference<>();
        AtomicReference<Throwable> cancellationFailure = new AtomicReference<>();

        // This strong reference must remain live until terminal callback/drain.
        MessageCallback callback = new MessageCallback() {
            @Override
            public void onMessage(Message message) {
                if (cancellationRequested.get() || isStopRequested(stopRequested)) {
                    requestCancellation(conversation, cancellationRequested, cancellationFailure);
                    return;
                }
                try {
                    if (onMessage != null) {
                        onMessage.accept(message);
                    }
                    if (isStopRequested(stopRequested)) {
                        requestCancellation(conversation, cancellationRequested, cancellationFailure);
                    }
                } catch (Throwable failure) {
                    callbackFailure.compareAndSet(null, failure);
                    requestCancellation(conversation, cancellationRequested, cancellationFailure);
                }
            }

            @Override
            public void onDone() {
                terminal.countDown();
            }

            @Override
            public void onError(Throwable failure) {
                if (!cancellationRequested.get() && failure != null) {
                    callbackFailure.compareAndSet(null, failure);
                }
                terminal.countDown();
            }
        };

        conversation.sendMessageStream(contents, callback, Map.of(), null, null, null,
                Math.max(1, maxOutputTokens));

        long deadline = System.nanoTime() + timeout.toNanos();
        try {
            while (!terminal.await(POLL_MILLIS, TimeUnit.MILLISECONDS)) {
                if (isStopRequested(stopRequested)) {
                    requestCancellation(conversation, cancellationRequested, cancellationFailure);
                }
                if (System.nanoTime() >= deadline) {
                    IllegalStateException timeoutFailure = new IllegalStateException(
                            timeoutMessage == null || timeoutMessage.isBlank()
                                    ? "LiteRT-LM stream timed out" : timeoutMessage);
                    requestCancellation(conversation, cancellationRequested, cancellationFailure);
                    drain(terminal, timeoutFailure);
                    throw timeoutFailure;
                }
            }
        } catch (InterruptedException interrupted) {
            requestCancellation(conversation, cancellationRequested, cancellationFailure);
            try {
                terminal.await(CANCELLATION_DRAIN_SECONDS, TimeUnit.SECONDS);
            } catch (InterruptedException drainInterrupted) {
                interrupted.addSuppressed(drainInterrupted);
            }
            Thread.currentThread().interrupt();
            throw interrupted;
        }

        Throwable cancellationProblem = cancellationFailure.get();
        Throwable failure = callbackFailure.get();
        if (cancellationProblem != null) {
            if (failure != null && failure != cancellationProblem) {
                cancellationProblem.addSuppressed(failure);
            }
            throw new IllegalStateException("LiteRT-LM cancellation failed", cancellationProblem);
        }
        if (failure != null) {
            throw new IllegalStateException("LiteRT-LM stream callback failed", failure);
        }
    }

    private static boolean isStopRequested(BooleanSupplier stopRequested) {
        return stopRequested != null && stopRequested.getAsBoolean();
    }

    private static void requestCancellation(
            Conversation conversation,
            AtomicBoolean cancellationRequested,
            AtomicReference<Throwable> cancellationFailure) {
        if (!cancellationRequested.compareAndSet(false, true)) {
            return;
        }
        try {
            conversation.cancelProcess();
        } catch (Throwable failure) {
            // Do not fake terminal completion: native work may still be using the conversation.
            cancellationFailure.compareAndSet(null, failure);
        }
    }

    private static void drain(CountDownLatch terminal, Throwable primaryFailure) throws InterruptedException {
        try {
            if (!terminal.await(CANCELLATION_DRAIN_SECONDS, TimeUnit.SECONDS)) {
                primaryFailure.addSuppressed(new IllegalStateException(
                        "LiteRT-LM did not report a terminal callback within the cancellation drain window"));
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            primaryFailure.addSuppressed(interrupted);
            throw interrupted;
        }
    }
}
