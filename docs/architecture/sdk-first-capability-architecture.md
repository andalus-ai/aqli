# SDK-First Capability Architecture

## Status

Proposed architecture baseline for the incremental decomposition of `RunCommand`.
This document establishes dependency and contract rules; it does not require creating
all proposed modules in one change.

## Decision

AQLI uses a transport-neutral SDK contract and a shared application execution path.
CLI, REST, and gRPC are adapters over that path. They must not independently implement
inference semantics, validation, defaults, routing, streaming lifecycle, or cancellation.

The SDK is the canonical public API contract. Application services are the single
source of execution behavior. These are related but deliberately distinct responsibilities.

## Dependency direction

```text
CLI / REST / gRPC adapters
          |
          v
      AQLI SDK API
          |
          v
 Application API / services
          |
          +---- Text capability API
          +---- Audio capability API
          +---- Image capability API
          +---- Video capability API
          +---- Spatial capability API
          |
          v
 Runtime / model runners / Aljabr backends
```

Rules:

1. SDK API contains transport-neutral public request, response, capability, and streaming contracts.
2. Application services own orchestration, validation, defaults, capability dispatch, and execution lifecycle.
3. Capability API modules own capability-specific domain requests, responses, options, and contracts.
4. Capability API modules must not depend on Picocli, REST frameworks, gRPC, or concrete model runners.
5. CLI owns argument parsing, terminal interaction, and mapping from CLI options to SDK requests.
6. REST and gRPC own wire serialization and protocol concerns only.
7. Runtime and runner modules own model loading and execution; they do not own CLI or wire-protocol concerns.
8. Aljabr remains the computation/framework layer and is not coupled to AQLI transports.

## Canonical request model

Do not grow one flat request object with every modality-specific field.
Use a common request envelope for cross-cutting concerns (request identity, model
selection, session, streaming intent, common generation controls, metadata, and
execution hints) plus typed capability task payloads.

Capability-specific examples:

- Text: sampling controls, stop conditions, grammar, structured output.
- Audio: task (transcription, speech generation, transformation), input/output audio,
  voice, codec, sample rate, channels, bitrate, chunking, and audio streaming controls.
- Image: source images, dimensions, output count, image format, and image-generation controls.
- Video: frame inputs, timestamps, frame sampling, and output encoding.
- Spatial: point clouds, meshes, coordinate systems, geometry formats, and generation controls.
- Embedding: input collection, pooling, normalization, and output representation.

A request may contain multiple compatible task payloads. Multimodal requests must not
be artificially constrained to exactly one modality.

Avoid untyped string parameter maps as the long-term public contract. They may remain
as a compatibility bridge during migration, but each key must have an owner, documented
semantics, validation, and a removal/migration plan.

## Capability module structure

Introduce modules incrementally, only when a capability has a stable contract and
more than one meaningful consumer or implementation.

Target pattern:

```text
capabilities/<capability>/
  aqli-<capability>-api/
  aqli-<capability>-core/       # only when shared orchestration is needed
  aqli-<capability>-<runner>/   # concrete runner integration, when appropriate
```

The CLI may have capability-specific option/mapping packages or modules. Keep
Picocli annotations out of capability API modules. Do not create a separate CLI
module for every capability until independent packaging or dependency isolation
provides real value; packages are the default first step.

## Transport parity

For equivalent semantic inputs, CLI, REST, and gRPC must reach equivalent normalized
application requests and produce equivalent outcomes.

Conformance tests must cover:

- defaults and validation;
- model and capability selection;
- errors and error classification;
- streaming event ordering, completion, and failure;
- cancellation and resource cleanup;
- metadata and usage reporting;
- multimodal input/output behavior.

Compare normalized application requests, not raw CLI arguments, HTTP JSON, and protobuf
wire messages. Protocol-specific representations may differ while their semantics remain
the same.

## Migration constraints

- Preserve existing CLI behavior unless an intentional behavior change is separately
  specified and tested.
- Keep existing REST/gRPC wire compatibility where feasible; version breaking changes.
- Do not introduce a second generic generation request model that permanently duplicates
  the existing inference request model.
- Audit the current SDK `AqliClient.GenerationRequest`, SPI `InferenceRequest`, and
  application contracts before deciding which types become canonical and how adapters
  preserve compatibility.
- Do not move execution behavior into the SDK API artifact.
- Keep each extraction independently reviewable and testable.
- Do not make runtime/backend changes as part of transport-contract refactoring unless
  required by a proven contract gap.

## Initial decomposition sequence

1. Audit the existing SDK public facades, SDK implementation, application operations,
   internal SPI requests, REST resources, gRPC services, and runtime engine catalog.
2. Record the canonical public contract and compatibility strategy. Keep the current
   internal `InferenceRequest` as an execution SPI during migration; do not expose it
   as the final typed capability request.
3. Define the SDK capability discovery/registration boundary and shared invocation
   semantics by reusing existing contracts. Specify sync/async, streaming, cancellation,
   deadlines, validation, defaults, and error categories before choosing new interfaces.
4. Connect one shared application execution path to the SDK capability contract.
5. Adapt CLI, REST, and gRPC to construct the same canonical typed requests and invoke
   that shared path. Keep the CLI run registry limited to Picocli contributions.
6. Add normalized-request and cross-transport conformance tests before moving existing
   command behavior.
7. Extract the text CLI options and mapping into a CLI adapter contribution, preserving
   all current aliases, defaults, validation, and SDK behavior.
8. Prove the boundary with an additional capability (audio or image) before expanding
   to video, spatial, and other capabilities.
9. Reduce `RunCommand` to a thin command adapter and coordinator.

## Acceptance criteria

The architecture is considered established when:

- CLI, REST, and gRPC invoke the same application services;
- each capability's public parameters have one typed definition and validation owner;
- transport adapters contain no duplicate inference orchestration;
- capability APIs are usable without CLI, REST, or gRPC dependencies;
- parity tests demonstrate equivalent semantics across all enabled transports.


## Current contract audit (2026-11-14)

The initial source inspection found two distinct request models:

- `AqliClient.GenerationRequest` in `framework/sdk/aqli-sdk-api` is a small text-only public request (prompt, max tokens, temperature, top-p, stop tokens).
- `InferenceRequest` in `framework/spi/aqli-spi-inference` is the richer internal execution request. It carries messages, tools, streaming, provider/plugin selection, request context, metadata, attachments, and a generic parameter map. It also contains execution/runtime-oriented concerns, including a deprecated native `MemorySegment` context handle.

The SDK API Gradle module currently exports dependencies on both `spi:aqli-spi` and `spi:aqli-spi-inference` (as well as the multimodal SPI). This means the current public SDK boundary is not yet fully independent of the internal SPI boundary.

### Contract decision to make before extraction

Do not simply rename `InferenceRequest` as the SDK request. It is currently an internal execution envelope with compatibility and runtime concerns, and its generic parameter map is not a suitable long-term typed capability API.

Instead:

1. Define a transport-neutral SDK request envelope with stable public semantics.
2. Define typed capability task payloads in capability API modules and compose them for multimodal requests.
3. Keep `InferenceRequest` as an internal execution SPI model during migration.
4. Implement one application-layer mapper from SDK requests to the internal SPI request. All transports must call this same mapper/application service.
5. Keep compatibility adapters for existing SDK callers and existing REST/gRPC wire contracts while migrating.
6. Remove the SDK API's direct SPI exposure only after auditing every public SDK type and adapter dependency; do not remove those Gradle dependencies speculatively.

This gives the SDK a genuine single-source-of-truth role without leaking runner/runtime implementation details into its public contract.

## First typed text capability contract

The SDK API now defines the first typed capability payload under
`tech.kayys.aqli.sdk.capability.text`:

- `TextGenerationRequest` carries a model, immutable conversation messages, and typed generation parameters.
- `TextGenerationParameters` models sampling, token limits, penalties, grammar, structured output, and stop sequences. Unspecified values remain unset so defaults are applied once by the shared application execution boundary.
- `TextGenerationResponse` and `TextGenerationChunk` define completed and streaming output independently of a transport.
- `TextGenerationOperations` defines synchronous, asynchronous, and publisher-based streaming entry points. `AqliSdk` composes this capability while retaining its existing SPI-based methods for source/binary migration compatibility.

This is a first capability payload, not yet the complete cross-cutting invocation context. Request identity, caller/session metadata, deadlines, cancellation propagation, and shared error semantics must be owned by the application invocation boundary before transports are migrated. Do not add those concerns as ad hoc fields to each capability request.

Compatibility rules for the transition:

1. Existing `AqliSdk.createCompletion(InferenceRequest)` remains available as the legacy execution-SPI entry point.
2. Existing `AqliClient.GenerationRequest` remains unchanged until its callers and both remote implementations are migrated through a deliberate compatibility adapter.
3. The new API types must not depend on CLI, REST, gRPC, Quarkus, or concrete runners.
4. SDK core now owns the single mapper from this typed request into the existing execution SPI. The runtime inference port composes the typed operations, and the local SDK implements synchronous, asynchronous, and streaming calls through its existing engine catalog. Transport adapters must not write their own mapper.

## Provider-specific lifecycle capabilities

Provider-specific options must not be added to a generic lifecycle request merely because
one transport currently needs them. The Hugging Face pull path is the first concrete
example:

- `ModelPullRequest` remains provider-neutral (model spec, revision, format, force, and
  generic conversion/quantization controls).
- `HuggingFacePullRequest` owns Hugging Face repository options such as include patterns
  and task classification.
  It also carries optional repository architecture and metadata for manifest classification and provenance; the local SDK forwards these fields to the repository.
- `HuggingFaceModelOperations` is the SDK capability contract; the local SDK delegates
  execution to `HuggingFaceRepository`, which remains responsible for downloads and
  manifest persistence.
- CLI parsing and terminal progress stay in the CLI, but the command maps to the typed
  SDK capability instead of invoking the repository directly.
- REST maps `format`, `includePatterns`, and `taskType` into the same typed capability; gRPC maps `format`, `include_patterns`, and `task_type` into it. The gRPC additions use new protobuf field numbers, preserving existing field numbers and wire compatibility.
- Non-Hugging-Face REST/gRPC pulls continue through the provider-neutral `ModelPullRequest` contract.
- Both transports delegate execution to the SDK. REST's `BackgroundJobManager` only owns job lifecycle/progress storage; gRPC only owns stream adaptation and transport error mapping.
- CLI, REST, and gRPC therefore share the same `HuggingFaceModelOperations` capability and the same `LocalAqliSdk` repository delegation.

The capability result returns an opaque artifact URI rather than a local `Path`, keeping
the SDK contract usable by remote implementations. A local runtime may return a `file:` URI.

### Run-command automatic model preparation

`RunCommand` may still perform CLI-specific local-index checks and display pull progress, but it must not call `HuggingFaceRepository` directly. When its compatibility fallback needs to download a Hugging Face model, it maps the repository ID, revision, and preferred format into `HuggingFacePullRequest` and invokes `AqliSdk`/`HuggingFaceModelOperations`. The local SDK remains the adapter that delegates to the repository. This keeps explicit `aqli pull`, automatic `aqli run` preparation, REST, and gRPC on the same provider-owned download implementation.



## CLI capability extension SPI

The `aqli run` command supports an extensible CLI contribution boundary separate from
the SDK capability API. The initial module is `:cli:aqli-cli-spi`.

A provider is registered with the Java service provider mechanism at
`META-INF/services/tech.kayys.aqli.cli.spi.run.RunCapabilityProvider`. Each provider
creates one `RunCapability`, whose stable ID must match the provider's declared ID.
The ServiceLoader registry validates IDs eagerly, rejects duplicates and mismatches,
and exposes capabilities in deterministic ID order.

<<<<<<< HEAD
A CLI capability may contribute Picocli options, validate parsed input, and provide
dedicated subcommands beneath `aqli run` through `RunCapabilitySubcommand`. The
registry installs contributed commands using Picocli's active command factory; it
does not execute inference. Keep the existing flat `aqli run --...` invocation
available during incremental migration. This Picocli dependency is confined to the
CLI adapter extension boundary and must not leak into SDK capability modules or
REST/gRPC contracts.
=======
A CLI capability may contribute Picocli options to the run command and validate the
parsed invocation. This Picocli dependency is confined to the CLI adapter extension
boundary. It must not leak into SDK capability modules or REST/gRPC contracts.
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732

Request mapping is intentionally not represented as a generic map or a second
`RunRequest` envelope in this first increment. The next capability extraction must map
to the canonical typed SDK capability payload and shared application service once those
contracts are established. The registry remains discovery infrastructure; backend
selection and execution stay in runtime.

The base CLI should not depend on every optional capability provider. Distribution
assembly decides which provider modules are present, allowing third-party extensions
without edits to `RunCommand`.


## Registry ownership and capability lifecycle

AQLI has multiple registries/catalogs because they resolve different kinds of
extension points. They must not be collapsed into one registry.

| Boundary | Owns | Must not own |
| --- | --- | --- |
| SDK capability registry | Discovery and resolution of public SDK capability implementations | Picocli options, HTTP/protobuf DTOs, backend selection |
<<<<<<< HEAD
| CLI run capability registry | Picocli subcommand registration, option contributions, CLI validation, CLI-to-SDK request mapping | Canonical capability contracts, inference execution, backend selection |
=======
| CLI run capability registry | Picocli option contributions, CLI validation, CLI-to-SDK request mapping | Canonical capability contracts, inference execution, backend selection |
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
| Runtime engine catalog | Engine/backend discovery and selection for execution | Public capability semantics or transport parsing |
| REST/gRPC adapters | Protocol-specific endpoint/service wiring and wire mapping | Independent validation, defaults, dispatch, or execution semantics |

The lifecycle for adding a capability is:

1. Define its typed, transport-neutral SDK request/response contract and capability
   descriptor, reusing existing domain types where appropriate.
2. Define the shared application invocation and validation path for that capability.
3. Register the SDK implementation with the SDK capability registry.
4. Add optional transport adapters: CLI contribution, REST mapping, and gRPC mapping.
5. Connect runtime engine/backend implementations through the runtime engine catalog.
6. Verify all transports normalize to the same application request and observe the same
   execution, streaming, cancellation, and error behavior.

The SDK capability is independently usable without the CLI artifact. A CLI contribution
is optional packaging and must resolve the corresponding SDK capability by stable ID;
it is not the capability implementation itself.

## Existing implementation audit (2026-11-17)

The current codebase contains useful building blocks but does not yet implement the
complete SDK-first capability registry described above:

- `framework/sdk/aqli-sdk-api` exposes an `AqliSdk` facade whose primary completion
  method accepts the internal SPI `InferenceRequest`. It also exposes Aljabr multimodal
  SPI types and embedding SPI types. This is a compatibility surface, not yet the final
  typed AQLI capability API.
- `framework/sdk/aqli-sdk/src/main/java/tech/kayys/aqli/sdk/api/AqliClient.java`
  exposes a separate, smaller text-oriented public client contract and its own
  `GenerationRequest`. It must be reconciled with the broader SDK facade rather than
  treated as a second long-term canonical request model.
- `framework/sdk/aqli-sdk-core` contains `InferenceOperations`, `AqliChatService`,
  `TextGenerationRequestMapper`, and `RequestValidator`. These are existing
  application/SDK execution building blocks to audit and evolve before introducing
  parallel capability invocation interfaces.
- The internal SPI `InferenceRequest` contains runtime/execution context, a generic
  parameter map, and a deprecated native context handle. Keep it as an internal
  execution contract during migration; map canonical SDK requests to it in one shared
  application boundary.
- `:cli:aqli-cli-spi` provides `RunCapability`, `RunCapabilityProvider`, and
<<<<<<< HEAD
  `RunCapabilityRegistry` for Picocli contributions, plus `RunCapabilitySubcommand`
  for independently instantiated nested commands. It is intentionally not an SDK
=======
  `RunCapabilityRegistry` for Picocli contributions. It is intentionally not an SDK
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
  capability registry and must remain independent of canonical SDK semantics.
- The runtime engine catalog remains responsible for execution engine/backend selection.

Consequently, do not add a speculative generic `AqliCapability<R, S>` or a second
invocation envelope as the next code change. First document and test the canonical
request/response and invocation semantics against the existing SDK and application
contracts. The current CLI registry can then be connected to that stable SDK surface.


## Transport parity audit (2026-11-17)

The current REST and gRPC paths demonstrate partial reuse, but not yet semantic parity through
one canonical typed SDK capability API.

### REST server paths

- `ChatResource` maps its chat DTO into shared `Message` and `ChatParams` values, then
  delegates to `AqliChatService.chat(...)` or `streamChat(...)`. This is the strongest
  existing shared application path in the server API.
- `InferenceResource` accepts the internal SPI `InferenceRequest` directly from JSON and
  calls `AqliSdk.createCompletion(...)` / `streamCompletion(...)`. This leaks an execution
  SPI into the HTTP contract.
- `OpenAiChatResource` parses a JSON tree through `AgenticApiMapper` into an internal
  `InferenceRequest`, then invokes the SDK facade directly. Its mapping and error translation
  path is separate from `ChatResource`.
- `EmbeddingsResource` maps its wire payload to the internal SPI `EmbeddingRequest` and
  calls the SDK facade directly. This is another direct SPI boundary.

### gRPC server paths

- `AqliGrpcService` uses `AqliChatService` to construct internal requests, but invokes
  `sdk.createCompletion` / `sdk.streamCompletion` directly rather than using the same
  chat application methods as `ChatResource`.
- Its protocol-specific message mapping is reasonable, but its invocation, metrics, and
  failure handling are independently implemented.
- Streaming subscriptions are created inline. The service does not retain a cancellable
  subscription tied to the gRPC call lifecycle; cancellation/disconnect propagation must be
  addressed in the shared invocation design.

### Remote SDK client paths

- `AqliClient.GenerationRequest` is a second, compact text-generation request model
  (prompt, max tokens, temperature, top-p, stop tokens), separate from the broader SDK
  facade and internal `InferenceRequest`.
- `RestAqliClient` serializes that request to a `/v1/generate` endpoint and parses a
  legacy `GenerationResult`. Its streaming implementation is currently a placeholder that
  performs a normal generation and emits the complete text as one token; embedding is a
  zero-filled placeholder.
- `GrpcAqliClient` maps the same compact request to the `InferenceService` protobuf
  contract. The server-side `AqliGrpcService` shown in the API module implements the
  separate `AqliService` protobuf contract. These are distinct service definitions and
  should be reconciled rather than assumed to be equivalent.
- The REST and gRPC client implementations independently apply defaults and map request
  fields. For example, gRPC chooses configured defaults when request values are non-positive,
  while REST serializes the request record as supplied.

### Parity gaps to resolve

1. **Canonical request:** HTTP resources currently accept a mix of internal SPI DTOs,
   transport DTOs, and JSON trees. gRPC uses protobuf DTOs. Normalize all of them into
   the same typed SDK capability request.
2. **Validation/defaults:** centralize validation and defaults after transport mapping.
   Transport adapters should validate only protocol syntax/required wire fields.
3. **Invocation:** route REST and gRPC through the same SDK application operation, not
   separate direct facade calls and request builders.
4. **Streaming/cancellation:** define one streaming contract and cancellation propagation.
   In particular, a disconnected REST subscriber or cancelled gRPC call must cancel the
   underlying invocation consistently.
5. **Errors:** define stable SDK error categories and map them to HTTP status/error bodies
   and gRPC status codes. Do not let each resource invent its own category semantics.
6. **Metadata/context:** propagate request ID, user/session identity, trace context, API key,
   deadlines, and cancellation through one shared invocation context where supported.
7. **Compatibility:** preserve existing REST/OpenAI-compatible and protobuf wire schemas
   while mapping them to the canonical SDK model. Wire compatibility does not require
   identical JSON and protobuf shapes.
8. **Remote clients:** reconcile `AqliClient` with the primary SDK facade and bring the
   remote REST/gRPC clients onto the same canonical request/response contract. Replace
   placeholders and align client service definitions with the actual server endpoints.

### Recommended implementation sequence after this audit

1. Establish a transport-neutral typed text request/response contract in the SDK API,
   with an explicit compatibility plan for `AqliSdk`, `AqliClient`, and existing SPI types.
2. Introduce or identify one application invocation method that owns validation, defaults,
   execution, async behavior, streaming, cancellation, and error semantics.
3. Add adapter-level mapping tests proving REST and gRPC DTOs normalize to equivalent SDK
   requests. Include default values, stop sequences, tools, metadata, and stream flags.
4. Route `ChatResource`, `OpenAiChatResource`, `InferenceResource`, and
   `AqliGrpcService` through that shared application method in separate small changes.
5. Align the remote SDK REST and gRPC clients with the same canonical contract.
6. Only after those paths are covered, extract text CLI mapping into the CLI capability
   contribution.

This audit is a migration baseline, not a claim that the current transports already have
parity. It also does not authorize exposing `InferenceRequest` as the final public SDK model.


## SDK-owned conversation message boundary

The typed text-generation API now models conversation messages with
`SdkMessage` and nested SDK-owned content-part and tool-call types. The public
`TextGenerationRequest` must not expose `tech.kayys.aqli.spi.Message`,
`ToolCall`, or other execution SPI message types.

`SdkMessageMapper` in SDK core is the sole conversion boundary into the
legacy execution SPI. It preserves roles, text and multimodal content parts,
message names, tool calls (including function arguments and argument maps),
and tool-call IDs. Local and remote SDK implementations must consume the same
SDK-owned request shape; transport adapters must not perform this conversion.

This is an incremental boundary improvement, not yet a claim that the entire
SDK API is SPI-independent. Other legacy SDK methods still expose SPI and
Aljabr types and require their own audited compatibility migrations. Do not
remove the SDK API module's SPI dependencies until all public signatures and
downstream consumers have been migrated.
### Text tool-calling request support

The typed TextGenerationRequest also carries an immutable list of ToolDefinition values.
Tool definitions are part of the canonical text-generation input, not a transport-only
extension: REST, gRPC, and CLI adapters must map their tool declarations into this field.
The SDK-core TextGenerationRequestMapper transfers the list to the internal execution
request. The original three-argument constructor remains available and defaults tools to
an empty list, preserving source compatibility for existing SDK callers. Tool-choice
semantics remain a separate contract decision; adapters must not silently invent them.


### Text-generation tool-call results

The canonical TextGenerationResponse includes an immutable list of generated ToolCall
values. The local SDK adapter maps runtime tool-call names and arguments into the public
SDK result and assigns stable-per-response call IDs. The previous six-argument response
constructor remains source-compatible and defaults the tool-call list to empty. Transport
adapters should serialize these SDK tool calls rather than reconstructing them independently.


### REST chat typed SDK migration progress

The ChatResource non-streaming chat path now normalizes its wire messages and tool definitions
into TextGenerationRequest, then delegates execution to AqliChatService.generateText
and the SDK generateTextAsync operation. Sampling parameters are mapped once by the
shared chat service. Tool-call results come from TextGenerationResponse rather than being
reconstructed by the REST resource. The demo fallback SDK implements the typed operation
so the fallback path retains its behavior.

The typed stream contract now carries request IDs, sequence numbers, tool-call
start/delta/end events, usage, emission timestamps, and metadata. LocalAqliSdk maps
these fields from StreamingInferenceChunk without dropping them.

The REST chat streaming endpoint now normalizes its wire request into the same
TextGenerationRequest used by non-streaming chat and delegates to
AqliChatService.streamText. The service consumes the SDK JDK Flow publisher directly through Mutiny's
Flow-based publisher API, maps typed events back to the existing
StreamingInferenceChunk wire shape, and retains shared stream observability. This
preserves the current REST response schema while moving capability execution behind
the canonical SDK contract. Transport cancellation is delegated through the publisher
subscription bridge; end-to-end disconnect behavior still requires integration testing.


### gRPC chat typed SDK migration progress

The protobuf `ChatRequest` adapter now maps into the canonical
`TextGenerationRequest` through `GrpcInferenceRequestMapper`. The gRPC chat
and chat-stream methods invoke `AqliChatService.generateText` and
`AqliChatService.streamText`, respectively, matching the REST chat application
path. The protobuf `ChatResponse` schema remains unchanged; completion and
stream-completion endpoints remain on their legacy request path for a separate
migration.

For streaming chat, the service retains the Mutiny subscription and registers
the gRPC cancellation callback. Cancelling the gRPC call cancels the SDK stream
subscription. The transport still serializes only fields represented by the
existing protobuf schema; expanding protobuf tool-call or richer metadata fields
requires an explicit wire-compatibility decision.


## Current implementation audit (2026-11-19)

This section records the repository state observed on `main` during the next
implementation planning pass. It supersedes assumptions that the CLI capability
registry still needs to be introduced from scratch; the registry foundation and
first contributors already exist.

### Implemented foundations

- `:cli:aqli-cli-spi` exists and defines `RunCapability`,
  `RunCapabilityProvider`, `RunCapabilityOptions`, and
  `RunCapabilityRegistry`.
- `ServiceLoaderRunCapabilityRegistry` performs eager provider discovery,
  validates nonblank and matching provider/capability IDs, rejects duplicate IDs,
  and orders contributions deterministically.
- Built-in text and audio CLI contributions exist as
  `TextRunCapability` and `AudioRunCapability`, with ServiceLoader providers
  and typed option snapshots.
<<<<<<< HEAD
- `TextRunCapability` contributes `aqli run text`, which maps prompt and
  sampling options to `TextGenerationRequest` and calls the shared
  `AqliChatService`; the legacy flat `aqli run` path remains available.
=======
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
- `RunCommand` injects `RunCapabilityRegistry`; the CLI configuration layer
  integrates registry-contributed options with Picocli.
- The SDK API already contains a typed text capability:
  `TextGenerationRequest`, `TextGenerationParameters`,
  `TextGenerationOperations`, and associated message/response/chunk types.
- SDK core contains `TextGenerationRequestMapper` and
  `AqliChatService.createTextGenerationRequest`, as well as typed
  `generateText` and `streamText` operations.
- The CLI request assembly has been decomposed into
  `RunInferenceRequestAssembler` and focused text, audio, image, routing,
  runtime, tool, and RAG mapping components.

### Remaining boundary gaps

<<<<<<< HEAD
1. **CLI capability mapping is migrating incrementally.**
   The nested `aqli run text` adapter maps to the canonical typed SDK request,
   while other capabilities still need their own typed contracts and adapters.
   The CLI SPI remains limited to command registration and must not introduce
   an untyped parameter sink.

2. **The legacy flat text path still targets the internal execution SPI.**
   `TextRunRequestParameterMapper` applies `TextGenerationOptions` to an
   `InferenceRequest.Builder` through SDK-core mapping helpers. This remains
   deliberate compatibility behavior while the nested text command uses the
   typed SDK service path.

3. **The legacy CLI assembler still returns `InferenceRequest`.**
=======
1. **CLI capability contribution stops before canonical request mapping.**
   `RunCapability` currently registers options and validates parsed input.
   `RunCapabilityOptions` supplies typed snapshots, but the SPI does not yet
   define a capability-owned adapter that contributes a canonical SDK task
   request. This is intentional until the SDK/application invocation boundary
   is finalized; do not add a generic untyped parameter sink.

2. **Text CLI mapping still targets the internal execution SPI.**
   `TextRunRequestParameterMapper` applies `TextGenerationOptions` to an
   `InferenceRequest.Builder` through SDK-core mapping helpers. The typed
   `TextGenerationRequest` exists, but the `aqli run` assembly path has not
   yet migrated to construct and execute that typed request end-to-end.

3. **The CLI assembler still returns `InferenceRequest`.**
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
   `RunInferenceRequestAssembler.assemble` composes CLI-owned configuration
   into the internal SPI request. It remains a compatibility/execution bridge,
   not the final canonical SDK request assembly boundary.

4. **Cross-cutting invocation context is not yet unified.**
   The text request currently carries request/user/session/trace identifiers,
   metadata, API key, and a text-specific context field, while runtime and
   transport paths also have request context, timeout, priority, cache,
   cancellation, and streaming concerns. Do not add more duplicated fields
   until a shared invocation-context contract is reconciled with existing
   application/runtime contracts. In particular, credentials and process-local
   native handles must not become portable request payload fields.

5. **Legacy and typed SDK entry points coexist.**
   `AqliClient.GenerationRequest` remains a small prompt-oriented client
   convenience contract. `TextGenerationRequest` is the richer typed text
   capability contract. Internal `InferenceRequest` remains the execution
   SPI. They are not interchangeable; preserve deliberate compatibility
   adapters rather than adding another generic generation request type.

6. **Capability, CLI, and engine registries remain separate.**
   The existing CLI registry must remain limited to Picocli contributions.
   It must not become the SDK capability catalog or runtime engine catalog.
   Application capability discovery/dispatch should only be introduced after
   the canonical typed request and invocation semantics are established.

### Next implementation gate

The next code change should not create another registry or another request
envelope. First, define and test the shared application invocation boundary
that accepts the existing typed SDK text request and maps it once into the
internal execution SPI. Reconcile the required cross-cutting context
(request identity, session/trace metadata, deadlines, cancellation, streaming
intent, and error semantics) against existing runtime contracts.

Then migrate one path at a time:

1. Add normalized-request tests for the typed SDK text request and its mapping
   into execution SPI, including message/tool semantics and defaults.
2. Adapt the CLI text capability to produce the typed SDK request through a
   capability-owned adapter, while preserving current CLI aliases and behavior.
3. Route CLI text execution through the same typed application operation used
   by REST/gRPC/programmatic callers.
4. Keep non-text runtime hints and model/backend selection outside the typed
   text payload; retain them in the shared invocation/runtime context where
   they belong.
5. Add CLI/REST/gRPC conformance tests before migrating the next capability.

Do not start a separate CLI Gradle module per modality. The existing
`:cli:aqli-cli-spi` is the extension boundary; keep built-in capability
implementations in capability-owned CLI packages until independent packaging
or dependency isolation demonstrates a need for separate modules.
