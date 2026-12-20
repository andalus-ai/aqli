# LiteRT-LM streaming contract

This document defines the runtime and CLI callback lifecycle for AQLI's official LiteRT-LM JVM integration.

## API baseline

AQLI targets the callback-based `Conversation.sendMessageStream` API from LiteRT-LM 0.21.0. New execution code must use the typed JVM API; do not add reflection-based invocation or calls to deprecated `sendMessageAsync`.

## Runtime bridge

`LiteRTLmJvmBridge` is the canonical official LiteRT-LM execution adapter used by the AQLI runner.

- Use typed `Engine`, `EngineConfig`, `Backend`, `Conversation`, and `MessageCallback` APIs.
- Keep a strong callback reference through terminal completion.
- Use LiteRT-LM's native `maxOutputToken` parameter and retain AQLI's tokenizer-aware or approximate output limiter as an emission guard.
- On output-limit cancellation, call `cancelProcess()` and wait for the terminal callback before closing the conversation.
- On request cancellation, timeout, or interruption, request cancellation and allow a bounded callback-drain period before conversation cleanup.
- Restore the thread interrupt flag when interrupted.
- Propagate callback/output failures; do not treat intentional cancellation as a generation failure.
- Keep the Gemma 4 max-context and speculative-decoding policies at the engine configuration boundary.

The raw TFLite/FFM `CompiledModel` path remains separate for non-LiteRT-LM artifacts. It must not be used as an implicit fallback for an initialized `.litertlm` engine unless the runtime policy explicitly permits that behavior.

## CLI path

`LiteRTConversationExecutor` currently owns the CLI's typed conversation callback lifecycle. The runner bridge and CLI executor share the upstream API and lifecycle invariants, but retain separate request/config adapters until prompt normalization, sampler defaults, token accounting, timeout source, and backend diagnostics are represented by a common execution contract.

## Remaining consolidation

The next consolidation should extract the shared callback/drain state machine without coupling CLI output formatting to the runner. Keep these concerns separate:
- request-to-prompt normalization and message conversion,
- sampler and conversation configuration,
- provider selection and actual fallback reporting,
- output token accounting,
- callback lifecycle, cancellation, and timeout,
- CLI presentation and metrics.

## Validation gates

Before promoting beyond draft:
- Resolve `com.google.ai.edge.litertlm:litertlm-jvm:0.21.0` in the AQLI Gradle build.
- Compile runner and CLI against the published JVM artifact.
- Run callback completion, output-limit, timeout, interruption, and callback-failure tests.
- Run real `.litertlm` inference on CPU and Apple Metal, including cancellation.
