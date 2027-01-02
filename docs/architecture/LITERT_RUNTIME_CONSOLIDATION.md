# LiteRT runtime ownership and lifecycle

This document records the current consolidation boundary for LiteRT in AQLI.

## Module responsibilities

### `:runner:litert:aqli-runner-litert` — canonical runtime implementation

Owns:

- LiteRT-LM JVM integration for `.litertlm` language-model artifacts.
- Java FFM / native LiteRT execution for supported non-LLM `.tflite` and task artifacts.
- Model-specific execution paths only where the generic runtime cannot provide equivalent behavior.
- Runner/session lifecycle, pooling, timeout propagation, cancellation, diagnostics, and backend reporting.

This is the source of truth for execution behavior. Do not add another LiteRT engine implementation in the facade or plugin-registration modules.

### `:runner:litert:aqli-plugin-runner-litert` — runner SPI adapter

Owns only the `RunnerPlugin` lifecycle and request/response adaptation.

- Create one provider for the plugin lifecycle, not one provider per request.
- Reuse the provider's session manager across requests.
- Keep backend selection in plugin initialization configuration; request parameters may still carry request-specific model path, generation options, and timeout.
- Shutdown the provider once when the plugin is shut down.

### `:runner:litert:aqli-litert-core` — compatibility SDK facade

This module currently exposes the older `LiteRTSdk` and `LiteRTInferenceEngine` API. Keep it as a compatibility facade while consumers are migrated. It must delegate to the canonical runtime and must not own a parallel native execution policy, session pool, or backend selector.

Do not remove this module until downstream consumers and published API compatibility have been audited.

## Runtime lifecycle invariants

1. A session pool key identifies the tenant, model ID, normalized model path, and complete runner configuration. Reusing a model ID with a different artifact or backend configuration must not reuse an old native runner.
2. A session context is an exclusive lease. A runner may be active for at most one inference at a time.
3. Releasing a lease more than once is a no-op after the first release. It must not duplicate an idle entry or over-release a semaphore.
4. Pool shutdown rejects new leases, closes idle runners immediately, and defers closing active runners until their leases are released.
5. Pooled FFM resources must be accessible from worker threads other than the thread that created the runner. Use a shared arena for that lifecycle.
6. Provider initialization failures are fatal for that operation. Do not log and continue with an uninitialized provider.
7. Per-request timeouts must be preserved when adapting requests into the native runner.
8. Backend metadata must distinguish requested and selected providers. `LiteRTExecutionStatus` reports the initialized execution path and fallback reason; it deliberately labels native delegate utilization as unverified when the underlying API cannot prove actual hardware execution. A requested GPU/NPU backend is never proof that inference ran there.

## Execution status propagation

- `LiteRTInferenceRunner` reports the initialized LiteRT-LM execution path; `LiteRTCpuRunner` exposes the same status for LLM artifacts and a conservative CompiledModel status for non-LLM artifacts.
- `LiteRTSessionManager` exposes statuses for active and idle pooled sessions without exposing tenant IDs, model IDs, or filesystem paths.
- Inference responses and streaming chunks carry `execution_provider`, `requested_backend`, `selected_backend`, `fallback_applied`, `backend_fallback_applied`, and `fallback_reason` metadata. The plugin health/metadata views include the current pooled-session status snapshot.
- `selected_backend=ACCELERATOR` on the generic CompiledModel path means LiteRT reports full model acceleration; it does not identify a specific accelerator or prove that every operation ran on it. Partial acceleration is reported as `PARTIAL_OR_CPU`.

### Canonical execution-status semantics

`LiteRTExecutionStatus` is the single immutable status contract shared by the runner,
session manager, inference response metadata, and plugin diagnostics.

- `executionProvider` identifies the initialized execution path (for example,
  `OFFICIAL_LITERTLM_JVM` or `LITERT_COMPILED_MODEL`).
- `requestedBackend` and `selectedBackend` describe backend selection separately.
- `fallbackApplied` is true only when initialization succeeded through a fallback
  path. An unavailable runner may carry a failure reason while keeping
  `fallbackApplied=false`.
- `backendFallbackApplied` is true only when a successful fallback selected a
  different backend from the requested backend.
- `actualProviderReported` remains false until the underlying runtime provides
  authoritative per-operation hardware-provider evidence.

Do not encode an unverified execution path as a selected hardware backend. A
successful initialization is not, by itself, proof of GPU, Metal, NPU, or CPU
kernel utilization.

## Execution paths

- `.litertlm` LLM artifacts: prefer Google's official LiteRT-LM JVM runtime when present and successfully initialized.
- `.tflite`, `.task`, and other supported non-LLM artifacts: use the Java FFM / CompiledModel path.
- Gemma-specific paths remain only when correctness or measured performance demonstrates a necessary capability gap. They must not become a second general-purpose LiteRT-LM runtime.
- Python is not an AQLI inference fallback.

## Verification contract

- Pull-request CI runs the LiteRT runner and plugin module test suites on the JVM. This covers deterministic status, session-pool, and plugin request/metadata behavior without requiring a native LiteRT installation or model download.
- `LiteRTNativeBindingsIntegrationTest` is an opt-in native model-load smoke test. Set `LITERT_LIBRARY_PATH` and `AQLI_TFLITE_MODEL_PATH` (or `AQLI_TFLITE_MODEL_URL`) to run it. It currently validates environment/model creation, CompiledModel creation, and buffer requirements; it does **not** execute a model inference and is not evidence of CPU/GPU/NPU delegate utilization.
- `LiteRTLmMacGpuIntegrationTest` is an opt-in generation smoke test for macOS on Apple silicon. Set `AQLI_LITERTLM_MAC_GPU_MODEL_PATH` to a locally provisioned `.litertlm` artifact and run `./gradlew :runner:litert:aqli-runner-litert:test --tests '*LiteRTLmMacGpuIntegrationTest'`. It requires the official JVM provider, GPU selection without fallback, and non-empty output. It skips without a configured model or on non-Apple-silicon platforms.
- GPU selection is not proof of Metal delegate utilization. Confirm actual hardware execution with runtime diagnostics or profiling before claiming Metal acceleration. CPU generation and accelerator fallback verification remain separate integration work; keep these results distinct from JVM unit tests and the native model-load smoke test.
- Real `.litertlm` generation is covered by the opt-in `LiteRTLmJvmIntegrationTest`. Provision a local model and set `AQLI_LITERTLM_MODEL_PATH=/absolute/path/to/model.litertlm` (or `-Daqli.litertlm.model-path=...`), then run `./gradlew :runner:litert:aqli-runner-litert:test --tests '*LiteRTLmJvmIntegrationTest'`. The test does not download models, explicitly requests CPU, asserts the official LiteRT-LM JVM provider was initialized, and requires non-empty generated output. It is skipped when no model path is configured.
- Apple Metal generation and accelerator fallback verification remain separate hardware-gated integration work. Keep those results distinct from JVM unit tests and the native model-load smoke test.

## Remaining consolidation work

- Audit `aqli-litert-core` consumers and reduce it to a compatibility facade without breaking published API compatibility.
- Add integration coverage using a real `.litertlm` artifact on CPU and Apple Metal before declaring Gemma 4 support production-ready.
- Validate accelerator selection and fallback on supported hardware. Keep delegate utilization explicitly unverified wherever the runtime API does not expose authoritative evidence.
