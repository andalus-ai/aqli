# AQLI Codebase Quality Audit

## Snapshot and scope

- Repository: `andalus-ai/aqli`
- Branch: `main`
- Audited commit: `dfa8b582bddf47d32d22803ede6f522725d28235`
- Snapshot date: 2026-11-21
- Method: recursive Git tree inventory, targeted source/build/documentation inspection, duplicate-name and similarity checks.
- Validation: this was a static repository inspection. No Gradle build, test suite, runtime inference, or hardware benchmark was run as part of this snapshot.

This is an incremental audit ledger, not a claim that every file has been semantically reviewed. Findings are labeled as confirmed, candidate, or pending so that structural cleanup does not remove behavior based on filenames alone.

## Inventory

| Measure | Snapshot |
|---|---:|
| Git tree entries (files and directories) | 4,025 |
| Java files | 2,136 |
| Java main-source files | 1,650 |
| Java test-source files | 482 |
| Java files outside conventional `src/` roots | 4 |
| Repeated Java basenames | 41 groups |

Repeated basenames include legitimate types in different bounded contexts, package descriptors, and compatibility façades. They are review signals, not a deletion list.

## Current-main status refresh

This section supersedes the original snapshot's open/closed status where later merged changes are listed. The inventory above was recomputed from the current `main` tree at the audited commit.

| Earlier finding | Current status on audited `main` | Evidence / remaining action |
|---|---|---|
| #2 duplicate ONNX CLI diagnostics capability | **Resolved** | PR #662 removed the unregistered duplicate; retain the registered diagnostics capability. |
| #7 redundant Gradle declarations and duplicate repository entry | **Resolved** | PR #660 removed the redundant declarations. Keep future settings/build declarations single-sourced. |
| #8 root README license metadata and relative links | **Resolved** | The README now reflects Apache-2.0 and the current tracked paths. |
| #15 installer bootstrap recursion | **Resolved** | PR #661 corrected the bootstrap chain and repository defaults. |
| #16 obsolete `ui/` build/install paths | **Resolved** | PR #661 aligned the local build/install paths with the current `cli/` and API layout. |
| #20 invalid API Gradle project path | **Resolved** | The installer/build composition uses `:api:aqli-api`, not the former `:framework:api:aqli-api` logical path. |
| #21 structured response rendering and async timeout defects | **Resolved** | PRs #664 and #665 fixed the compile-time renderer extraction and standard timeout failure semantics. |
| #23 duplicate ONNX and Safetensors quota implementations | **Partially resolved** | PRs #662 and #663 removed the two verified duplicates. Other Safetensors same-name candidates remain under review. |
| #17 stale module-selection manifest | **Open / guarded by pending PR** | The current selection file still contains project paths from an older Gradle graph. PR #667 adds a fail-fast validator before optional publication; it does not yet replace the stale selection. |
| #3 and #4 Safetensors excluded sources/tests and near-duplicate candidates | **Open** | Requires source-set, consumer, CDI/service, and test migration analysis before removal. |
| #24 SDK transport conformance | **Open** | Continue against the existing SDK consolidation plan; do not create another client abstraction. |

The current tree scan found 2,136 Java files, 1,650 under main-source roots, 482 under test-source roots, and 41 repeated Java basename groups. Repeated basenames remain review signals, not automatic duplication defects. In particular, the three Safetensors `SlidingWindowAttention` classes and the generation/tooling `BeamSearchDecoder` pair require call-site and test tracing before consolidation.

PR #667 is not part of the audited `main` snapshot until merged. Its validator protects the optional local publication path from stale module paths; the actual module-profile reconciliation remains a separate acceptance item.

## Confirmed findings

### 1. CLI classes have excessive responsibility and size

| File | Lines |
|---|---:|
| `cli/aqli-cli/.../commands/FeaturesCommand.java` | 8,270 |
| `cli/aqli-cli/.../commands/ExtensionsCommand.java` | 2,858 |
| `cli/aqli-cli/.../commands/RunCommand.java` | 2,856 |

`FeaturesCommand` contains many nested command, report, scaffold, migration, backup, and manifest types. `ExtensionsCommand` builds numerous reports across plugin, runner, model-family, and runtime concerns. `RunCommand` combines option handling with provider routing, model preparation, audio/TTS, ONNX diagnostics, direct runner paths, and terminal output.

**Disposition:** decompose incrementally along demonstrated capabilities and application-service boundaries. Keep Picocli parsing and terminal concerns in the CLI; move reusable behavior to the owning runtime/application capability. Do not perform a mechanical one-class-per-file split.

### 2. Duplicate ONNX CLI capability implementation

The following files exist in both `commands/diagnostics` and `commands/onnx`:

- `OnnxDiagnosticsRunCapability`
- `OnnxDiagnosticsRunCapabilityProvider`
- `OnnxDiagnosticsRunOptions`

The two capability implementations are identical after removing the package declaration and comments. Both advertise the same capability ID, `onnx-diagnostics`. The CLI `RunCapabilityProvider` service file registers the `commands.diagnostics` provider.

**Disposition:** audit all imports, tests, registrations, and consumers; retain one canonical diagnostics capability and remove the redundant package only after confirming no reflective or compatibility consumer depends on it.

### 3. Safetensors source and tests are excluded from the active source set

`runtime/runner/safetensor/aqli-safetensor-engine/build.gradle.kts` excludes:

- Three tracked main-source classes under `engine/lifecycle/`.
- Two tracked main-source classes under `safetensor/mask/`.
- The `engine/forward/` test directory, which currently contains 41 test files.
- Eight additional individually named test files that exist in the tree.

Two configured exclusions currently appear stale because the corresponding paths are absent from the audited tree: `SafetensorProviderConfig.java` and `InferenceModelPathResolverTest.java`.

**Disposition:** map each excluded class/test to the current implementation and coverage. Re-enable migrated tests, repair stale tests where practical, or document a time-bounded exclusion with an owner and removal condition. Do not delete the 41 forward tests before checking whether they cover behavior that has moved to Aljabr or another test suite.

### 4. Safetensors contains near-duplicate implementation candidates

The following same-named pairs share very high normalized token similarity:

- `engine/generation/BeamSearchDecoder` and `engine/tooling/BeamSearchDecoder` (approximately 98%).
- `engine/generation/attention/SlidingWindowAttention` and `engine/tooling/SlidingWindowAttention` (approximately 95%).

The session manager pair under `engine/session` and `engine/tooling` differs more substantially and must be compared semantically rather than treated as a clone.

**Disposition:** inspect call sites, model semantics, performance requirements, and tests; establish a canonical implementation only where behavior is truly equivalent. Keep provider/model-specific policy separate where it is genuinely different.

### 5. SDK and runtime repeated names include compatibility and ownership ambiguity

Examples include multiple `AqliSdk` façades, `AqliClient` contracts, `ExecutionEngine` types, `ExecutionSession`, `ModelLoadException`, and `ExecutionContext`.

Some SDK duplicates are explicitly deprecated compatibility interfaces. Others may represent separate contracts or different layers.

**Disposition:** document canonical package/module, compatibility status, real consumers, and removal conditions. Audit the runtime execution types for overlapping semantics before consolidation.

### 6. Root-level historical and scratch artifacts need classification

The root contains large or development-oriented files including `README2.md` (~298 KB), `aqli-refactor-changes.txt` (~176 KB), `deps.txt` (~135 KB), `aqli-safetensor-java.patch`, and `TestDylib.java`.

**Disposition:** identify whether each is maintained documentation, a reproducible tool, a migration archive, or a local experiment. Move maintained material into an appropriate documentation/tooling location; remove obsolete artifacts only after checking their provenance and references.

### 7. Build configuration contains redundant declarations

- `settings.gradle.kts` calls `includeOptionalProject("audio:aqli-audio-core", ...)` three times.
- `cli/aqli-cli/build.gradle.kts` declares `:audio:aqli-audio-core` twice.
- The Safetensors engine build repeats `mavenLocal()` in its repository list.

**Disposition:** remove redundant declarations in a focused build-configuration change after verifying project inclusion and dependency resolution are unchanged.

### 8. Root README has incorrect license metadata and broken relative links

- The README badge and license statement say MIT, but `LICENSE.md` contains Apache License 2.0.
- The README links to `LICENSE`, which does not exist in the tree.
- The CLI README link points to `ui/aqli-cli/README.md`, which does not exist in the tree; the tracked module guide is under `cli/aqli-cli/README.md`.

**Disposition:** correct the badge, license text, and links together.

### 9. Architecture documents need an explicit current-state/target-state distinction

The architecture describes a long-term direction in which engine-neutral SPIs move to Aljabr, while current AQLI source and build modules still contain AQLI-owned SPI and compatibility contracts. The distinction is strategically valid but needs to be explicit to prevent premature deletion or duplicate contract creation.

**Disposition:** clarify that migrations are incremental and require an Aljabr-owned contract, published compatibility, migrated consumers, and tests before removing an AQLI contract.

## Incremental work plan

| Workstream | Scope | Acceptance gate |
|---|---|---|
| A. Guidelines and docs | SOLID in practice, proportional abstractions, reuse, package/module ownership, dead-code policy, API and DX rules | AGENTS.md and architecture docs agree; README links and license are correct |
| B. CLI capability cleanup | ONNX duplicate capability; Features/Extensions/Run command decomposition | One provider registration per capability; shared services own reusable behavior; CLI behavior tests pass |
| C. Safetensors source-set cleanup | Excluded source, 49 excluded tests, duplicated attention/decoder candidates | Every exclusion has an owner/reason/removal condition; migrated tests are enabled or explicitly tracked |
| D. SDK and runtime contracts | SDK façades, request/response duplication, execution/session/context types | Canonical API documented; compatibility wrappers have verified consumers and removal conditions |
| E. Module graph | Gradle inclusion, dependency scopes, package placement, cross-module cycles | Dependency direction is verified; optional modules and external composite builds remain optional |
| F. Repository hygiene | Root scratch artifacts, stale docs, generated outputs, scripts | Every retained root artifact has an owner and purpose; dead artifacts are removed safely |
| G. Guardrails | Architecture tests and lightweight static checks | CI catches forbidden dependency direction, stale exclusions, duplicate service IDs, and documentation drift |

## Working rules

1. Keep each PR focused on one architectural purpose.
2. Preserve runtime and CLI behavior unless a separate behavior change is explicitly tested.
3. Do not infer dead code from a filename, directory, or lack of direct imports alone; account for service loading, CDI, reflection, configuration, and published consumers.
4. Do not create abstractions or modules just to satisfy a pattern. Make each extraction improve ownership, reuse, testability, or dependency isolation.
5. Do not move tensor, model-format, compute-backend, or low-level execution ownership from Aljabr back into AQLI.
6. Report exact tests/builds run and any platform-specific validation still outstanding.

### 10. SDK public contracts need consolidation and a compatibility map

The current source exposes multiple SDK entry points:

- `framework/sdk/aqli-sdk-api` defines `tech.kayys.aqli.sdk.AqliSdk`, which extends typed `TextGenerationOperations` but also exposes `createCompletion(InferenceRequest)` using the AQLI SPI request type.
- `AqliClient` exists in both `tech.kayys.aqli.sdk` (the `aqli-sdk` module) and `tech.kayys.aqli.sdk.api` (the `aqli-sdk-api` module). Both are public interfaces and expose different request/result shapes.
- Embedding request/response types exist in both the SDK model package and the inference SPI package.
- The repository's SDK-first guidance already says that SDK-owned typed request contracts should be canonical and that SPI conversion belongs in SDK core.

**Disposition:** map all public signatures, implementations, service providers, examples, and consumers. Choose the canonical SDK API per use case, keep the SPI conversion in the application/SDK implementation boundary, and define deprecation/removal conditions for legacy methods and façades. Do not remove SPI dependencies or compatibility methods wholesale.

### 11. The documented module map and optional Gradle registrations need reconciliation

The architecture table lists modules such as `framework/spi/aqli-spi-model` and multiple backend/runner projects that are not present as Gradle build files in the audited tree. `settings.gradle.kts` still contains optional registrations for some absent module paths. It also conditionally includes five sibling Wayang provider modules under AQLI's `:plugins` project group when a Wayang checkout exists.

**Disposition:** compare the documented module map with the actual Gradle project graph and published artifacts. Remove stale declarations/documentation only after checking whether the path is intentionally supplied by an external workspace, a generated project, or a future optional integration. Keep AQLI independently buildable without Wayang.

### 12. Additional repeated implementation names in the Safetensors tooling package

The `engine/tooling/` package contains five classes. Four repeat names and behavior already present in more domain-specific packages:

- `MultiTenantQuotaService` in `engine/tooling` is identical to `engine/routing/MultiTenantQuotaService` after package/comment normalization.
- `BeamSearchDecoder` closely matches `engine/generation/BeamSearchDecoder`.
- `SlidingWindowAttention` closely matches the generation attention implementation.
- `ConversationSessionManager` overlaps with `engine/session/ConversationSessionManager`, but the two versions have materially different APIs and behavior.

The `ToolCallingEngine` source itself does not reference those four classes. That alone does not prove they are unused: CDI discovery, other module consumers, tests, or reflective wiring may still depend on them.

**Disposition:** trace injection and call sites, compare tests, then retain the canonical capability implementation and make tooling depend on it rather than carrying copied implementations. The session manager requires a behavior-level migration plan.

### 13. Other same-name contracts and implementations require bounded-context review

The basename scan also found repeated names such as `ExecutionEngine`, `ExecutionSession`, `ExecutionContext`, `ModelLoadException`, `ModelException`, `MetricsCollector`, `TokenizerFactory`, `TenantResolver`, `KVBlock`, and `UnifiedKVCache`.

These span framework contracts, runtime implementations, SDK compatibility, and model/provider-specific modules. They are not all defects. The audit must compare fully qualified names, public signatures, dependency direction, semantics, and migration state before consolidation.

## Additional audit limitations

- Repository-wide code search did not return indexed results for the targeted class names in this snapshot. Therefore, no deletion decision is based on a claim that a class has zero references.
- Cross-repository consumers and published Maven artifacts require separate inspection before public API or package removals.
- Platform-specific execution, native resource behavior, and model correctness require focused builds/tests and, where relevant, hardware validation.

### 14. Gradle's declared optional surface is broader than the checked-in build graph

The audited tree contains 77 Gradle build files. The active settings file contains 84 non-commented `includeOptionalProject` declarations, but a number of registrations have no matching in-repository module directory. Some are intentionally external (the sibling Wayang integrations), while others point to absent AQLI paths such as `framework/spi/aqli-spi-model`, `runtime/backend/*`, and older GGUF converter/core modules.

The tree also contains build files for projects that are not part of the active settings graph. The optimization section explicitly labels most optimization plugins experimental/unintegrated and includes only KV-cache by default; ONNX export/helper, pickle, TensorRT plugin, Quarkus extension, and YAFF stub projects also need an explicit active/experimental/legacy status.

**Disposition:** publish a truthful module matrix with one status per project: default build, opt-in build, external composite integration, experimental/unintegrated, legacy/not included, or removed. Remove stale registrations for capabilities now owned by Aljabr (especially backend and model SPI paths) after confirming no supported workspace relies on them. Do not equate the presence of a `build.gradle.kts` file with inclusion, publication, or runtime support.
## Existing architecture work to continue (avoid parallel plans)

This audit is a cross-cutting inventory. It does not replace the repository's more detailed ownership and migration documents. Use those as the source of truth for implementation sequencing and acceptance gates:

- [Module Ownership Matrix](MODULE_OWNERSHIP_MATRIX.md) — placement rules and the existing ExecutionEngine overlap finding.
- [Aljabr–AQLI Ownership Audit](ALJABR_AQLI_OWNERSHIP_AUDIT.md) — execution-engine and Safetensors class-by-class migration boundaries.
- [Inference Contract Migration Audit](INFERENCE_CONTRACT_MIGRATION_AUDIT.md) — direct contract comparisons, consumer-inventory requirements, and compatibility gates.
- [SDK Contract Consolidation](SDK_CONTRACT_CONSOLIDATION.md) — identifies tech.kayys.aqli.sdk.api.AqliClient in aqli-sdk-api as the canonical public client contract and the root-package tech.kayys.aqli.sdk.AqliClient as the legacy surface.
- [RunCommand Decomposition Plan](RUN_COMMAND_DECOMPOSITION_PLAN.md) — existing staged plan for extracting CLI execution lifecycle, model resolution, dispatch, audio/media and diagnostics.
- [Safetensors Engine README](../../runtime/runner/safetensor/aqli-safetensor-engine/README.md) — records that excluded legacy tests are migration work, not passing coverage.
- [Optimization Architecture](../../runtime/optimization/ARCHITECTURE.md) — records the status and default-build policy for experimental optimization modules.

The SDK source inspection in this audit adds one point to the existing SDK decision: the broad tech.kayys.aqli.sdk.AqliSdk interface in aqli-sdk-api still exposes AQLI SPI types such as InferenceRequest and EmbeddingRequest. Keep that compatibility/API-surface issue distinct from the canonical AqliClient decision; do not create a third public client abstraction.

For each workstream, update its existing migration document rather than maintaining competing plans. This audit should remain a concise index of verified structural findings and cross-cutting cleanup status.
### 15. Installer scripts can recurse instead of installing

The current bootstrap chain is circular:

- `scripts/install.sh` downloads and runs `scripts/install-cli.sh`.
- When Homebrew is unavailable, `scripts/install-cli.sh` downloads and runs `scripts/install.sh` again.

On a machine without the Homebrew path, this can recurse indefinitely instead of invoking the actual source installer, `scripts/install-local-runtime.sh`. The installer scripts also hardcode `bhangun/aqli` in their repository defaults/comments, while the current repository and README entry point are `andalus-ai/aqli`.

**Disposition:** make one bootstrap path download/checkout the selected repository revision and invoke the local runtime installer exactly once. Keep repository/branch configurable, use one canonical default, and test the no-Homebrew path as well as the already-installed/update path. Do not use a piped script for a child installer that assumes its own on-disk repository path.

### 16. Development and local installation scripts retain obsolete `ui/` paths

The checked-in layout places the CLI in `cli/aqli-cli` and the API server in `framework/api/aqli-api`, but:

- `scripts/run-dev.sh` looks for `ui/aqli-cli/build/aqli.jar` and tries to build with `-p ui/aqli-cli`.
- `scripts/build-aqli.sh` reports the output at `ui/aqli-cli/build/aqli.jar`.
- `scripts/install-local-runtime.sh` copies the API Quarkus runtime from `ui/aqli-api/build/quarkus-app`.

The same installer correctly uses `:cli:aqli-cli:quarkusBuild` and the `cli/aqli-cli` source module, so its CLI path and API copy path disagree.

**Disposition:** centralize module/output paths or derive them from Gradle project paths. Validate build, run, local install, API runtime copy, and native install from a clean checkout.

### 17. The current module-selection manifest is mostly from an older project graph

`scripts/module-selection-current.env` lists 63 Gradle project paths. A comparison against the current `settings.gradle.kts` and tracked module build files matched only 20 of those paths; 43 names do not map to an active current project. Examples include old `:backend`, `:models`, `:core:aqli-tensor`, `:core:aqli-tokenizer-core`, old Safetensors modules, and `:framework:api:aqli-api` (the current logical project path is `:api:aqli-api`).

`scripts/build-aqli.sh` and `scripts/install-local-macos.sh` source this manifest and turn its `MODULES` entries into Gradle build/publication tasks. The build wrapper skips only a subset of legacy names, so the remaining absent project paths can still be passed to Gradle.

**Disposition:** replace the stale module list with the actual active Gradle project graph and an explicit capability/profile selection. Let Gradle resolve transitive project dependencies from the CLI/API composition roots instead of maintaining a second hand-written list of obsolete module names. Preserve profile properties for backend/format selection.

### 18. CLI command documentation does not match registered Picocli commands

The current `AqliCommand` top-level registration does not include `mcp`, `providers`, or `convert`. The `ConvertCommand` source is marked "CURRENTLY DISABLED" and is not registered. The extension/component command is registered as `modules`, and system information is exposed by `info`, not `system info`.

**Disposition:** derive the command table from the actual top-level Picocli registration and command annotations. Mark disabled commands as unavailable rather than advertising them. Verify the command help output after changes.

### 19. Several maintained user guides still describe the previous product/build architecture

- `docs/QUICKSTART.md` describes the former ML framework, Maven artifact `aqli-ml-api`, old package names, old repository and example paths.
- `framework/sdk/README.md` describes the older `AqliSdkFactory`/SDK-core architecture without identifying the canonical public `AqliClient` API or compatibility layers.
- `framework/sdk/aqli-sdk/README.md` is only a one-line placeholder.
- `framework/api/aqli-api/README.md` instructs developers to use Maven wrapper commands although the module is a Gradle/Quarkus project.
- `docs/README_API.md` links to a missing `API_TEST_SCRIPT.sh` and describes an older server workflow.
- `cli/aqli-cli/README.md` lists unregistered commands and old `bhangun/aqli` release/Homebrew URLs.

**Disposition:** these guides have been aligned in this audit branch: the quickstart now uses the current Gradle/CLI flow and typed SDK example; SDK READMEs distinguish the canonical `sdk.api.AqliClient` from legacy surfaces; the API README uses Gradle commands/output paths; the API index no longer links to a missing test script; and the CLI README reflects registered Picocli commands. The remaining SDK transport behavior is tracked separately below.
### 20. Local installer also used an invalid API Gradle project path

The local runtime installer invoked `:framework:api:aqli-api:quarkusBuild`, but the actual logical Gradle project path declared by settings is `:api:aqli-api`. The source directory path and Gradle project path are different concepts; both must be derived from the settings mapping.

The local installer and build wrapper have now been corrected in the focused installer follow-up to build the current CLI/API composition roots and use the current source/output directories. The separate `module-selection-current.env` list remains stale: 43 of its 63 declared project paths do not map to the active project graph. It is still consumed by the optional local Maven publication flow in `install-local-macos.sh`, so that opt-in compatibility path remains a follow-up item.
### 21. CI exposed two pre-existing correctness defects during the audit

The first focused build-config PR triggered the repository's current CI and exposed two unrelated baseline failures:

- `RunCommand.printResponse` had an incomplete extraction to `RunResponseContentRenderer`: the structured-output call was opened as a block, its duplicate OCR/JSON implementation remained inline, and the method boundary was missing. This caused `RunCommand.java:2467` to fail compilation. The follow-up removes the duplicate rendering path, honors the renderer's boolean result, preserves media/telemetry handling, and removes the unused start-time parameter.
- `LocalAqliSdk.createCompletionAsync` used Mutiny's default timeout failure, while the existing async SDK contract tests require `java.util.concurrent.TimeoutException` as the `CompletableFuture` failure cause. The follow-up maps the timeout operator to the JDK exception while retaining the timeout operator.

These are correctness fixes, not regressions introduced by the Gradle declaration cleanup. The focused fixes are tracked in [PR #664](https://github.com/andalus-ai/aqli/pull/664) and [PR #665](https://github.com/andalus-ai/aqli/pull/665). CI must be rerun after those changes land before treating the baseline as green.
### 22. Two additional CLI god classes need staged decomposition

The command inventory found:

- `FeaturesCommand.java`: 8,270 lines, 59 types, 14 Picocli command annotations and approximately 331 methods. It combines command registration, feature scaffolding/code generation, JAR/ZIP package parsing, installation/backup/rollback, migration, repair, collision detection and output rendering.
- `ExtensionsCommand.java`: 2,858 lines and approximately 130 methods. It assembles module, plugin, unified-runtime, model-family, tokenizer, extension-availability, audio and route-benchmark reports in one command class.

These should not be rewritten wholesale. The new [CLI Command Decomposition Plan](CLI_COMMAND_DECOMPOSITION_PLAN.md) defines staged extraction boundaries, compatibility gates and proportionality rules. Keep CLI-specific services in the CLI module until a second consumer justifies promoting a stable contract into a shared module.
### 23. Duplicate implementations removed in focused follow-ups

Two exact/near-exact duplicates have been isolated into small cleanup PRs:

- The unregistered `cli.commands.onnx` diagnostics capability duplicated the maintained `cli.commands.diagnostics` implementation. The diagnostics provider was the one registered with `ServiceLoader`, and `RunCommand` consumed its options type. The duplicate package and its package-local test are removed in [PR #662](https://github.com/andalus-ai/aqli/pull/662).
- `safetensor.engine.tooling.MultiTenantQuotaService` duplicated the routing package's service implementation. The tooling copy had no dedicated test and was not referenced by `ToolCallingEngine`; the duplicate is removed in [PR #663](https://github.com/andalus-ai/aqli/pull/663).

These changes are intentionally isolated so CI can prove the remaining code does not depend on the deleted copies.


### 24. SDK transport implementations do not yet conform to the canonical client contract

The canonical `tech.kayys.aqli.sdk.api.AqliClient` now exists, but the current adapters expose materially different and sometimes misleading behavior:

- The canonical builder has no API-key/credential or request-timeout configuration, while the server security filter requires `X-API-Key` or Bearer authentication.
- The REST adapter calls `/v1/generate`, which is not a current server route; it does not send credentials, fakes streaming with a single non-streaming response, returns zero-filled embeddings, and advertises streaming support.
- The current server routes are `/v1/chat/completions` (including SSE streaming), `/v1/embeddings`, and `/v1/completions` / `/v1/completions/stream`.
- The gRPC adapter uses plaintext only, has no auth metadata/deadline configuration, and does not report embedding support despite implementing embedding calls.
- The embedded adapter reports every feature as supported and computes generation duration from a timestamp captured after inference.
- The CLI adapter fakes streaming and returns empty embedding vectors.
- The legacy remote adapter also targets stale `/v1/generate` routes.
- The public feature enum omits embeddings, and the stream contract has no explicit cancellation operation.

The existing [SDK Contract Consolidation](SDK_CONTRACT_CONSOLIDATION.md) now records the exact adapter defects and a bounded conformance sequence. Do not add another public SDK abstraction to work around these gaps. First make capability reporting honest, then implement or explicitly disable unsupported operations, add credentials/timeouts, align REST wire mapping with the server contract, and run a shared contract suite across transports.
The REST mapping is also structurally incompatible beyond the URL: the request body omits the builder-configured model, and the response is parsed as `GenerationResult` even though the current server returns either the native `InferenceResponse` shape or OpenAI `choices/usage` JSON. Correcting only the endpoint would not make the adapter functional.
There is no `src/test` tree in the `framework/sdk/aqli-sdk` implementation module. Existing SDK API tests cover typed text contracts, while local SDK tests cover the separate `LocalAqliSdk`; no shared contract tests exercise the canonical REST/gRPC/embedded/CLI adapters or their provider factory. This is a material validation gap for the public SDK.
The local client adapter is also misplaced: `EmbeddedAqliClient` lives in the facade module and `AqliClientFactory` locates Quarkus Arc by reflection to obtain `InferenceEngine`. The separate `runtime/sdk/aqli-sdk-local` currently implements the broad `AqliRuntime` aggregate, not the canonical `sdk.api.AqliClient` provider. The existing SDK consolidation document now records this boundary mismatch and the required move to explicit local-provider composition.


### 25. Safetensors duplicate-name review: separate copied code from separate capabilities

A source-level pass over the repeated Safetensors names confirms that the basename scan contains both genuine copy candidates and distinct implementations. The following distinctions are important before any removal:

| Candidate | Verified source evidence | Safe disposition |
|---|---|---|
| `engine/generation/BeamSearchDecoder` vs `engine/tooling/BeamSearchDecoder` | Both are approximately 240 lines and implement the same beam expansion, log-softmax, top-K selection, length-normalized scoring, and decode-step flow. Differences are mainly package/import/type spelling. The repository tree contains no dedicated BeamSearchDecoder test. | Strong duplicate candidate. Make generation the canonical owner, but first establish all CDI, direct-import, reflective, and external consumers; then migrate callers and add behavior tests before deleting tooling copy. |
| `engine/generation/attention/SlidingWindowAttention` vs `engine/tooling/SlidingWindowAttention` | Both build the same causal sliding-window mask and resolve model window settings. The generation implementation additionally exposes layer-index-aware window selection for mixed sliding/full-attention models; the tooling copy does not. | Prefer the generation attention implementation. Migrate callers only after checking whether tooling consumers rely on the older API; add tests for layer-specific behavior and boundary positions. |
| `safetensor/mask/SlidingWindowAttention` | A third implementation uses a different mask sentinel (`-1e10f` rather than negative infinity) and lacks the generation implementation's layer-aware API and full-attention fallback behavior. The entire `safetensor/mask/**` main-source package is excluded by the module's Gradle source set. | Treat as excluded legacy source, not as an active competing implementation. Verify there are no generated/reflection consumers, then remove or migrate it in a dedicated change; do not merge its semantics into the active path blindly. |
| `engine/lifecycle/GracefulShutdownHandler` vs `engine/warmup/GracefulShutdownHandler` | Both track in-flight requests, but the lifecycle version exposes `enterRequest/exitRequest`, while the warmup version exposes `tryAcquire/release` and includes a JAX-RS drain filter. The entire `engine/lifecycle/**` main-source package is excluded. | Not behaviorally interchangeable. Keep the compiled warmup implementation as the active shutdown boundary unless a migration explicitly replaces its HTTP-drain behavior. The excluded lifecycle copy should be removed only after consumer and compatibility checks. |
| `engine/lifecycle/MemoryPressureMonitor` vs `engine/warmup/MemoryPressureMonitor` | The lifecycle copy samples JVM heap usage with a scheduled executor; the warmup copy is a Quarkus readiness health check with heap/off-heap pressure concepts and a virtual-thread monitor. The lifecycle package is excluded from main compilation. | Distinct designs, not a safe deduplication. Decide whether heap-only monitoring is still required; otherwise retire the excluded copy. Keep the readiness integration and lifecycle ownership explicit. |
| `engine/session/ConversationSessionManager` vs `engine/tooling/ConversationSessionManager` | The session-package implementation has a lifecycle lock, explicit session deregistration, retained-session leases, and KV-release deferral. Its lifecycle test covers replacement, ownership isolation, leases, and capacity eviction. The tooling copy uses Arc fallback lookup and has a simpler close/eviction path without the same lease guarantees. | The session-package implementation is the stronger canonical candidate. Do not replace it with the tooling copy. Trace tooling-package consumers and migrate them to the session package only after preserving the lease and registry lifecycle contract. |

<<<<<<< HEAD
The Gradle source-set declaration also excludes existing test files, not merely obsolete source paths: all `engine/forward/**` tests, several planning tests, five named FlashAttention tests, and `SafetensorProviderCompatibilityTest`. Those files remain in the repository but are not compiled by this module's normal test source set. This is a validation gap to resolve test-by-test; an exclusion is not evidence that the corresponding behavior is covered elsewhere.
=======
The Gradle source-set declaration also excludes existing test files, not merely obsolete source paths: The current test-tree inventory contains 150 Safetensors test source files. The configured exclusions match 50 existing files: 42 under `engine/forward/`, four FlashAttention tests, two planning tests, `EngineIntegrationTest`, and `SafetensorProviderCompatibilityTest`. A separate stale exclusion for `RequestQuantizationPlannerTest.java` referred to a file absent from the current tree and is removed in PR #727. The resulting active source-tree inventory is 100 test files, subject to successful compilation and execution. all `engine/forward/**` tests, several planning tests, five named FlashAttention tests, and `SafetensorProviderCompatibilityTest`. Those files remain in the repository but are not compiled by this module's normal test source set. This is a validation gap to resolve test-by-test; an exclusion is not evidence that the corresponding behavior is covered elsewhere.
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732

**Call-site limitation:** the connected repository's code-search endpoint returned no indexed matches for these identifiers in this snapshot. The source tree and full source files establish the duplication and semantic differences above, but do not establish that a class has no CDI, reflection, service-loading, downstream-module, or published-artifact consumers. No source deletion is proposed from this inspection alone. The next implementation increment should add explicit tests for the maintained generation/session owners, trace consumers through the actual build graph and runtime wiring, and then remove one proven duplicate at a time.
