# LiteRT-LM streaming contract

This document defines the callback lifecycle for AQLI's official LiteRT-LM JVM integration.

## API baseline

AQLI targets the callback-based `Conversation.sendMessageStream` API from LiteRT-LM 0.21.0. Do not add new calls to the deprecated `sendMessageAsync` method.

## Typed JVM executor

`LiteRTConversationExecutor` is the typed JVM path used by the CLI.

- Keep a strong reference to the callback until `onDone` or `onError` reports terminal completion.
- Use the native `maxOutputToken` parameter and retain AQLI's output limiter as an emission guard.
- On output-limit cancellation, call `cancelProcess()` and wait for the terminal callback before closing the conversation.
- On timeout or interruption, request cancellation and allow a bounded callback-drain period before closing the conversation.
- Restore the thread interrupt flag when interrupted.
- Ignore native `onError` notifications caused by an intentional cancellation, but propagate callback/output and cancellation-operation failures.
- Treat callback and cancellation completion as idempotent; never emit output after cancellation has been requested.

## Reflective runtime bridge

`LiteRTLmJvmBridge` remains the runtime fallback path for now. It already prefers `sendMessageStream` and retains a legacy reflective fallback for older runtimes.

Do not remove the reflective bridge or route it through the CLI executor until the runtime and CLI have a single shared generation contract for:
- prompt normalization,
- sampler configuration,
- backend and cache configuration,
- exact output-limit behavior,
- timeout source,
- cancellation semantics, and
- provider/fallback diagnostics.

The next consolidation should make the runtime bridge use the typed API directly once the dependency and packaging baseline is merged and the remaining behavior differences have been reconciled.

## Validation gates

Before promoting this change beyond draft:
- Resolve `com.google.ai.edge.litertlm:litertlm-jvm:0.21.0` in the AQLI Gradle build.
- Compile the runner and CLI against the actual published JVM artifact.
- Run callback completion, output-limit, timeout, interruption, and callback-failure tests.
- Run real `.litertlm` inference on CPU and Apple Metal, including cancellation.
