# RunCommand Decomposition Assessment and Execution Plan

## Purpose

Decompose `cli/aqli-cli/.../RunCommand.java` along real capability and adapter boundaries. The goal is not merely to reduce line count: reusable behavior must move to the module that owns it, while Picocli parsing, CLI policy, terminal rendering, and process behavior remain at the CLI boundary.

<<<<<<< HEAD
This assessment is based on the repository `main` baseline at commit `138a96ec597e3c38c862186d74d6878242b741b6`. At that baseline, `RunCommand.java` is 5,749 lines and its `run()` method spans approximately lines 537–1703 (about 1,167 lines). These counts are baseline measurements and will change as the plan is executed.
=======
This assessment is refreshed against the current `main` source: `RunCommand.java` is 2,763 lines (the earlier 5,749-line measurement is historical). The current file already has capability option groups and several extracted collaborators; future work must consolidate those existing pieces rather than re-create them.
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732

## Guardrails

- Follow the root `AGENTS.md`: inspect callers, tests, dependencies, and related implementations before moving behavior.
- Prefer existing capability modules. Do not create a module for an arbitrary helper.
- Move implementation, tests, and resources together; update every consumer and remove stale copies.
- Keep framework contracts dependency-light; runtime capabilities may depend on framework contracts and lower-level runtime modules; CLI depends on capabilities, never the reverse.
- Keep CLI option interpretation, terminal presentation, interactive prompts, shell command construction, and process exit behavior in CLI.
- Keep MOSS-specific model behavior with MOSS; ONNX session/graph/cache execution with the ONNX runner; generic TTS behavior provider-neutral.
- Keep audio and media behavior reusable outside CLI. Keep generic cross-modality artifacts in media, audio-domain behavior in audio.
- Preserve behavior and public API compatibility unless a specific change is justified. Avoid broad renames and unrelated cleanup.
- Each PR should have one architectural purpose and focused tests. Do not claim local tests were run unless they were actually run.

## Current ownership already extracted

The following existing work is considered part of the target architecture and must be reused rather than duplicated:

- `RunStreamChunkHandler` — CLI stream chunk presentation/routing and token timing.
- `StreamingAudioChunkRouter`, `StreamingAudioOutputSession`, and `LivePcmAudioPlayer` — audio chunk routing, output buffering/file lifecycle, and PCM preview.
- `AudioMetadataSidecarStore` and `ImageMetadataSidecarStore` — reusable metadata persistence/integrity operations.
- `MossTtsOptimizedCacheMaintenance` and `MossTtsOnnxCacheDiagnostics` — runner-owned MOSS/ONNX cache maintenance and snapshots.
- `ModelSourceResolver` and `ModelSourceRoutingPolicy` — CLI-specific source classification and CLI routing policy.
- `TerminalDownloadProgressRenderer`, replay builders/parsers, and shell-command formatter — CLI presentation/replay boundaries.
<<<<<<< HEAD
- `RunStreamMetrics` — stream timing, token-rate, and route-metadata aggregation.
- `RunResponseCompletionCoordinator` — derives non-streaming response metrics and coordinates terminal completion reporting, route benchmark recording, and telemetry; `RunCommand` retains response content and media presentation.
- `PromptlessExtensionModelPolicy` — WebWorld promptless-run eligibility.
- `StandaloneRunPolicy` — eligibility rules for simple-text LiteRT/GGUF fast paths, evaluated from typed CLI option snapshots.
- `GgufStandaloneRunArguments` — standalone GGUF argument construction, preserving CLI option precedence.
- `HuggingFaceRunModelFallback` — CLI-side local-index lookup, SDK pull invocation, progress output, and post-pull index refresh.
- `RunRouteValidationCoordinator` — effective execution-route metadata, selected-route preflight checks, and structured route-report preparation; rendering and exit handling remain in the CLI command.
- `RunExecutionRoutePreparationCoordinator` — resolves provider-compatible local artifacts, applies ordered alternate-runtime selections, and validates the resulting route; route policies remain authoritative, while the command renders returned messages and continues.
- `AudioMetadataReplayCliHandler` — replay sidecar loading and applying replay values as CLI defaults; audio option registration, parsing, and terminal notices remain at their existing boundaries.
- `AudioRunRequestParameterMapper` — maps the immutable audio CLI option snapshot, including quality-preset resolution, into the audio section of the shared inference request; MOSS-specific codec reference resolution remains in the CLI.
- `QuantizationCliRenderer` — shared rendering of quantization settings and quant-cache metadata for Run and Chat CLI output.
- `ImageInputCliHandler` — normalizes, deduplicates, and validates image paths from the immutable vision-input option snapshot; terminal error emission remains in `RunCommand`.
- `MediaOutputCliHandler` — owns CLI media publication, audio extension inference, and stream-output cleanup; `RunCommand` now delegates directly instead of retaining pass-through wrappers.
- `MossTtsCliDiagnosticsHandler` — consumes an immutable TTS/CLI option snapshot and explicit SDK/runner dependencies; owns diagnostics/warmup/cache-prune operation dispatch and codec readiness while `RunCommand` retains process-exit handling.
- `SafetensorRunModelSourceResolver` — owns CLI indexed-source lookup, conversion-source discovery, and Safetensors intent classification; shared checkpoint-path normalization and validation are owned by `SafetensorCompatibilityPreflightValidator`.
- `DirectSafetensorRunCliPolicy` — adapts the run command's provider/path/options to the existing runtime direct-route policy and owns CLI-specific refusal explanations; the runtime policy remains the source of execution eligibility.
- `RunStreamCliHandler` — owns stream-specific CLI buffer setup, chunk sink wiring, completion metrics/reporting, fallback presentation, and resource cleanup; `RunCommand` supplies request state and command-owned rendering callbacks.
- `LlamaCppFallbackCliHandler` — owns non-streaming llama.cpp fallback request mapping and CLI attempt/reporting; streaming fallback continues through `RunStreamExecutionCoordinator`.
- `LlamaCppSafetensorConversionCliHandler` — owns CLI configuration/progress/error adaptation for converting a local Safetensors checkpoint before explicit llama.cpp execution; `RunCommand` applies the resulting GGUF path to its request state.
- `OnnxDiagnosticsCliHandler` — owns ONNX diagnostics/probe dispatch and reporting; `RunCommand` retains process-exit handling.
- `OpenAiSseRenderer` — owns OpenAI-compatible SSE chunk/final-event serialization shared by `run` and interactive chat; each adapter retains request ID policy and stream lifecycle.
- `RunProviderHintCliHandler` — owns `aqli run` compatibility/quota hint selection and terminal rendering; the command supplies provider/model/error context.
- `RunPositionalArgumentPolicy` — owns legacy positional `--output` repair and unexpected positional-argument validation; `RunCommand` applies the typed repaired state.
- `RunMediaSidecarCliHandler` — owns standalone audio/image metadata sidecar verify and refresh operation dispatch; `RunCommand` retains replay and inference state.
- `RunPlatformPreflightCliHandler` — owns `aqli run` Metal initialization, verbose platform reporting, native-runtime status, and CPU-fallback refusal policy.
- `RunEarlyFastPathCliHandler` — owns cached Gemma/LiteRT and local Safetensors→llama.cpp pre-resolution fast paths; `RunCommand` applies returned state and exit callbacks.
- `RunLateStandaloneCliHandler` — owns late LiteRT/GGUF standalone invocation and status/fallback translation; eligibility and arguments remain with existing standalone policy/argument owners.
- `OpenAiSseRenderer.completionId` — owns completion-ID fallback generation shared by `run` and chat adapters.
- `RunModelSourceResolutionCoordinator` — owns the precedence of explicit local inputs, indexed models, and repository preparation; it reuses the existing resolvers and returns CLI messages/state for `RunCommand` to render and continue routing.
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732

Do not reintroduce these responsibilities into a new facade or duplicate their calculations.

## Responsibility assessment

| Concern currently in RunCommand | Correct ownership |
|---|---|
| Picocli options, inherited environment, interactive policy, terminal messages, JSON/SSE formatting, auto-open, process exit | CLI adapter |
| CLI provider aliases, MCP selection, local-path precedence, option validation | CLI policy |
| Local model index lookup, repository artifact resolution, downloads, import/copy mechanics | Existing repository/model-resolution capability where semantics are reusable; CLI supplies explicit CLI policy |
| Runner/provider/format selection | Canonical SDK/runtime route policy and contracts; CLI translates flags |
| Direct Safetensors, GGUF, LiteRT execution and compatibility checks | Corresponding runner/runtime capabilities; CLI selects explicit mode and reports errors |
| InferenceRequest assembly from CLI flags | A focused request-mapping boundary; canonical request semantics stay in SPI/SDK |
| Stream subscription, fallback decision, stream resource lifecycle, completion coordination | Shared stream/runtime orchestration only where it is transport- and presentation-neutral; CLI supplies output/error callbacks |
| Audio chunk decoding/classification, buffering, atomic file output | Audio capability (already substantially extracted) |
| Output path choice, extension override warnings, auto-open, terminal save messages | CLI |
| Cross-modality artifact integrity/metadata | Media capability; audio-specific metadata in audio capability |
| MOSS model/codec layout, tokenizer, model-specific diagnostics | MOSS integration |
| ONNX graph/session/cache execution and warmup | ONNX runner |
| CLI diagnostic option handling, terminal/JSON diagnostic rendering | CLI presentation |
| Metric calculation/recording | Observability/metrics capability when reusable; terminal formatting stays CLI |
| Response text/JSON rendering, SSE envelope, terminal statistics | CLI presentation |

## Decomposition sequence

### Stage 0 — Baseline and behavior characterization

- Inventory all Picocli options, injected services, mutable command state, method groups, call sites, tests, and module dependencies.
- Add focused tests around request semantics, route selection, stream completion/failure, output publication, and exit behavior before moving their implementations.
- Identify global/static state and test leakage in the Quarkus command tests.
- Record the exact Gradle tasks and CI checks relevant to each touched module.

**Exit criteria:** each planned extraction has a known caller set, behavior contract, test location, and dependency direction.

### Stage 1 — Stream execution lifecycle

<<<<<<< HEAD
=======
**Completed package-consolidation slice:** the existing CLI stream collaborators now live together under `tech.kayys.aqli.cli.commands.run.stream`:

- `RunStreamExecutionCoordinator` — subscription, one fallback attempt, terminal signaling and interruption.
- `RunStreamChunkHandler` — CLI chunk routing/presentation callbacks and token timing.

Their tests moved with the implementation. This is a package ownership cleanup only; it does not claim that the coordinator is a shared runtime service or change its execution semantics. The coordinator's tests cover primary success/failure, fallback success/failure, chunk callback failure, null stream, and interruption. Preserve this boundary; do not duplicate it in another stream facade.


>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
- Keep `RunStreamChunkHandler` as the chunk/presentation adapter and `StreamingAudioChunkRouter` as the audio capability router.
- Isolate the remaining subscription/fallback/completion lifecycle from the large `run()` method.
- Separate transport-neutral stream timing/resource coordination from CLI callbacks. Do not move terminal output or Picocli state into audio/runtime modules.
- Ensure primary and fallback streams share the same finalization behavior and that all error/interruption paths close PCM and encoded-audio resources exactly once.
- Add deterministic tests for success, primary failure with fallback, fallback failure, null stream, and interruption.

**Exit criteria:** `run()` delegates stream lifecycle through a focused boundary; chunk interpretation remains in the existing handler/router; tests prove cleanup and completion behavior.

### Stage 2 — Model source and artifact resolution

- Separate CLI source intent (explicit `--modelFile`, `--modelDir`, positional path, provider aliases, MCP, route-report mode) from actual resolution.
- Audit `LocalModelIndex`, `LocalModelIndexResolver`, `ModelSourceResolver`, HF/Kaggle/local repository modules, and SDK model preparation before moving any implementation.
- Reuse existing repository contracts/services. Move only genuinely reusable index/artifact operations out of CLI; do not move Picocli policy into SDK.
- Remove duplicate path/format/provider inference once a single owner is established.

**Exit criteria:** CLI policy produces a clear model-source intent; reusable repository work is not implemented in `RunCommand`; all supported source types retain existing precedence.

### Stage 3 — Execution planning and dispatch

- Make runner selection and effective execution mode explicit before execution.
- Audit direct Safetensors, standalone GGUF, standalone LiteRT, cached LiteRT QAT, and normal SDK paths.
- Keep engine implementations in their respective runner modules and ensure Aljabr remains the single source of truth for engine-neutral tensor/model behavior.
- Preserve explicit-engine refusal semantics; do not silently route an explicit Java request to a different engine.
- Converge response/error/metrics semantics where possible without introducing a generic facade that merely wraps existing calls.

**Exit criteria:** CLI constructs an explicit execution decision and delegates to the selected runtime capability; runner selection is testable without invoking model execution.

### Stage 4 — Inference request composition

- Isolate mapping from CLI options to `InferenceRequest` parameters, messages, metadata, tools, RAG, audio/TTS, and multimodal settings.
<<<<<<< HEAD
- Route CLI inference request construction through one assembler; remove abandoned duplicate request-builder paths after behavior is covered by assembler tests.
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
- Keep Picocli option defaults and CLI-only flags at the boundary.
- Reuse canonical SPI request types; do not create duplicate DTOs or make framework contracts depend on Picocli.
- Test option combinations and metadata precedence.

**Exit criteria:** request construction is independently testable and the command no longer assembles the full request inline.

### Stage 5 — Audio and media output completion

- Reuse the existing audio output session/router and media/audio sidecar stores.
- Separate audio/image byte decoding and artifact publication from CLI naming/presentation only where a real reusable consumer exists.
- Keep output-path and extension policy, sidecar opt-in flags, terminal save messages, and auto-open in CLI.
- Reassess `LivePcmAudioPlayer`: it currently resides in audio-core but uses Java Sound and writes directly to `System.err`. Decide whether to inject a warning sink and/or isolate the Java Sound device adapter behind an optional boundary. Do not add a module unless the dependency boundary is real.
- Ensure failures in optional sidecars or playback do not fail inference.

**Exit criteria:** reusable artifact/audio operations have no CLI output dependency; output policy remains explicit at the adapter boundary.

### Stage 6 — TTS and ONNX diagnostics/operations

- Keep MOSS model/codec resolution, ONNX graph/cache operations, warmup, and runner diagnostics with their respective runner/model capabilities.
- Reuse the existing runner cache snapshot and optimized-cache maintenance APIs.
<<<<<<< HEAD
- Keep ONNX diagnostics/probe selection and reporting in `OnnxDiagnosticsCliHandler`; `RunCommand` only forwards the immutable option snapshot and handles the returned process exit code. Avoid moving terminal/JSON presentation into runner modules.
- Keep MOSS voice-catalog filtering and terminal/JSON rendering in a CLI handler that accepts immutable audio and voice-discovery option snapshots, not the entire `RunCommand`.
=======
- Extract only CLI-specific diagnostic orchestration/rendering from `RunCommand`; avoid moving terminal/JSON presentation into runner modules.
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
- Move MOSS codec repository acquisition only after confirming whether the repository operation is generic or MOSS-specific and whether another consumer exists.
- Keep TTS request/voice semantics provider-neutral; do not create an ONNX-only generic TTS layer.

**Exit criteria:** `RunCommand` does not perform ONNX/MOSS execution or duplicate runner diagnostics; CLI owns only option interpretation and report presentation.

### Stage 7 — Response reporting, metrics, and final cleanup

<<<<<<< HEAD
- Keep non-streaming metric derivation and completion side effects in `RunResponseCompletionCoordinator`; keep response content/media presentation in the command's CLI rendering path.
- Separate pure metric extraction/aggregation and reusable recording from CLI output.
- Keep response text, JSON, SSE, color, terminal statistics, and auto-open policy in CLI. Reuse the shared `OpenAiSseRenderer` for equivalent SSE serialization across `run` and interactive chat.
- Share quantization normalization and presentation across CLI commands through the quantization option owner.
=======
- Separate pure metric extraction/aggregation and reusable recording from CLI output.
- Keep response text, JSON, SSE, color, terminal statistics, and auto-open policy in CLI.
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
- Consolidate duplicate metadata parsing/formatting only where a shared owner is justified.
- Remove obsolete imports, state, helpers, and dependencies after all callers have migrated.
- Revisit command size and method cohesion; do not optimize for a target line count.

**Exit criteria:** `RunCommand` is a thin CLI composition/adapter that parses options, selects policies, invokes application/runtime capabilities, and renders results.

## Priority and PR strategy

1. **P0:** characterize stream lifecycle and execution behavior; no broad module moves before tests establish the contract.
2. **P1:** isolate stream lifecycle/fallback and cleanup (the remaining large inline execution block).
3. **P1:** audit and extract reusable model resolution/artifact work.
4. **P1:** explicit execution planning and runner dispatch.
5. **P2:** request composition.
6. **P2:** audio/media output boundary completion.
7. **P2:** ONNX/MOSS diagnostic orchestration.
8. **P3:** response metrics/reporting and final cleanup.

Each item should be a separate, reviewable PR when it crosses an ownership boundary. A PR may contain the implementation, its tests, and the minimal dependency/build changes required for that single purpose. Update this plan when repository inspection disproves an assumption or reveals an existing capability that should be reused.

## Validation approach

- Run focused module tests first for every changed capability.
- Run the CLI test suite for command wiring and behavior.
- Run affected Gradle compile/test tasks and CI workflows when available.
- Review the final diff for stale classes, imports, resources, dependencies, duplicate implementations, and dependency inversion.
- Mac hardware inference/performance tests are reserved for changes that affect actual Metal/native/device behavior; do not ask for hardware testing for pure Java refactors.
<<<<<<< HEAD
=======


## Capability-first package consolidation

Keep `tech.kayys.aqli.cli.commands.RunCommand` as the stable Picocli root entry point. Organize supporting CLI-only option groups, policies, mappers, and renderers under capability packages. The intended grouping is:

```text
commands/
  RunCommand                         # root command; no reusable capability implementation
  run/
    text/
    audio/
    vision/
    tools/
    retrieval/
    pipeline/
    model/
      source/
      repository/
      conversion/
    routing/
    execution/
    request/
    stream/
    output/
    diagnostics/
```

Existing packages such as `audio`, `route`, `pipeline`, `request`, `runtime`, `engine`, and `text` must be inventoried before moving. Consolidate them by capability and responsibility, not by mechanically nesting every class under `run`. Keep the stable root command FQCN and preserve public/internal callers while package moves are staged.

### Capability ownership and deployment packaging

| Concern | Owning layer/module | What remains in CLI |
|---|---|---|
| Text generation contract and invocation | SDK text capability + shared application execution path | Picocli text flags and request mapping |
| Audio/TTS behavior | audio capability/runtime; model/provider specifics stay with their runner | CLI audio options, playback selection and presentation |
| Vision/image/OCR | modality capability and corresponding runtime/runner | CLI paths, flags and rendering |
| Model source/repository lifecycle | SDK lifecycle contracts and repository runtime modules | source intent, precedence, progress display |
| Route selection and engine catalog | SDK/runtime route contracts and runtime catalog | translate explicit CLI flags, show selected route |
| Stream lifecycle | shared application/runtime only for transport-neutral semantics; CLI coordinator only for terminal callbacks | terminal chunk handling and process interruption policy |
| Output/media artifacts | media/audio runtime | output naming, auto-open and terminal messages |
| Metrics and diagnostics | observability and runner-owned diagnostics | diagnostic option parsing and terminal/JSON projection |

The current CLI build directly composes several runner implementations. That is a deployment-coupling issue, not a reason to move engine code into the CLI. Before optional deployment profiles are introduced, move direct runner references behind SDK/runtime capability boundaries and verify that Quarkus augmentation and service discovery work when a runner is absent.

Use curated deployment compositions (initial candidates: text-only, text-plus-audio, multimodal, full-development) over existing runtime capability modules. Add a dedicated distribution module only if it creates a separately buildable/packageable application artifact. Do not create one Gradle module per CLI capability or command. Each profile must document included implementations, native/device requirements, excluded providers, and startup/capability-inventory smoke tests.

### Latest completed audit slice — Safetensors artifact recognition

- Moved local checkpoint-directory and individual weight-file recognition into `SafetensorArtifactPathPolicy`.
- Kept Gemma 4 compatibility diagnosis in `SafetensorCompatibilityPreflightValidator`; it now consumes the artifact policy instead of owning filesystem classification.
- Updated `RunCommand`, `RunModelPathPolicy`, and `SafetensorModelSourceResolver` to use the shared artifact policy. Route reporting still receives explicit predicates and does not acquire filesystem ownership.
- Added focused path-policy tests and retained compatibility-preflight tests.
- This is a CLI ownership cleanup only: provider selection, source precedence, compatibility decisions, and inference routing are unchanged.
- Validation not yet run in this environment; run the focused CLI tests and compile check before merge.



### Latest completed source-resolution slice — Hugging Face pull progress presentation

- Extracted the inline PullProgress formatting callback from RunCommand into HuggingFacePullProgressRenderer under the existing CLI progress package.
- The renderer owns only terminal formatting and quiet-mode suppression; SDK pull orchestration, cache/offline/force policy, local-index refresh, and model-source decisions remain in their existing owners.
- Added focused tests for byte progress, status-only progress, and quiet mode.
- This keeps terminal presentation out of HuggingFaceRunRepositoryResolver and avoids conflating SDK PullProgress with the separate lower-level DownloadProgressListener renderer.
- Validation has not been run in this environment.


### Latest completed source-index consolidation — Safetensors lookup ownership

- Consolidated the exact-format Safetensors index lookup under `SafetensorModelSourceResolver`, which already owns Safetensors source recognition and checkpoint discovery.
- Removed the duplicate private wrapper from `RunCommand`; the cached Gemma 4 LiteRT QAT path now reuses the same lookup operation.
- Preserved `LocalModelIndexResolver.findExactFormat` semantics: exact reference, preferred `safetensor` lookup, then unfiltered fallback with format verification and existing-artifact validation.
- No SDK or runner dependency was introduced; this remains CLI model-source policy.
- Validation has not been run in this environment.


### Latest completed source-resolution slice — model-preparation progress presentation

- Extracted the SDK model-preparation progress callback from `RunCommand` into `ModelPreparationProgressRenderer` in the CLI progress package.
- Kept this separate from `HuggingFacePullProgressRenderer`: the preparation renderer retains the cyan status, 20-character progress bar, percentage, and completed/total MB display, while the Hugging Face renderer retains repository-pull wording.
- The renderer accepts an injected `PrintStream` and quiet-mode flag for deterministic tests; SDK preparation and repository-resolution behavior remain unchanged.
- `RunCommand` still owns the completion newline and preparation notices.
- Added focused tests for known totals, unknown totals, and quiet mode.
- Validation has not been run in this environment.

 
### Latest completed model-preparation outcome audit — preserve CLI ownership

- Audited every production caller of `RunModelPreparationResolver.resolve`: the current command has one call site.
- The caller owns terminal presentation and process flow: it prints notices, prints a prefixed error to stderr, returns on error, and separately returns when `stopExecution` is set.
- These are CLI-specific effects, not reusable outcome policy. Extracting a separate result renderer or generic error mapper would add an abstraction for a single five-line call site without creating a meaningful reuse or dependency boundary.
- Keep the resolver's structured result as the seam; keep terminal output and command termination in `RunCommand`. Revisit only if another transport/CLI command consumes the same preparation outcome.
- Corrected the resolver's recovery boundary: only SDK preparation exceptions enter recovery; fallback failures are not retried, and compatibility-check failures are not misclassified as preparation failures.
- Added focused regression tests for successful recovery, one-attempt fallback failure, and compatibility-check isolation.
- Validation has not been run in this environment.
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
