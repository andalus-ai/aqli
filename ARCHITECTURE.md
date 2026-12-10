# Aqli Architecture & Module Boundaries

## Vision: A Pure Inference Runtime

Aqli is the **inference/serving engine runtime** built on top of Aljabr. It is a
*pure runtime* — it provides no SPIs of its own in the long run. As SPI contracts mature,
they are elevated into Aljabr so that **any** compliant engine can implement them.

## Ecosystem Layer Order

```
Aljabr  (ML framework: tensors, backends, hardware, ALL serving SPIs)
     │  publishes as  tech.kayys.aljabr:*
     │  hosts:        aljabr-spi-inference  ← InferenceRequest/Response, Engine, Pipeline
     │                aljabr-spi-plugin     ← Plugin lifecycle contracts
     │                aljabr-spi-tokenizer  ← Tokenizer SPI
     │                aljabr-spi-model      ← ModelConfig, ModelRunner, Multimodal
     │                aljabr-tensor         ← Tensor, Shape, DType, ComputeBackend
     ▼
Aqli        (inference runtime: runners, repos, SDK, optimization plugins)
     │  publishes as  tech.kayys.aqli:*
     │  implements:   ModelRunner → GGUF, ONNX, LiteRT, Torch runners
     │                ModelRepository → HF, Kaggle, local, Panache DB
     │                AljabrPlugin → kv-cache, paged-attn, ...
     ▼
<<<<<<< HEAD
Wayang        (agent orchestration: RAG, MCP tools, providers, plugins)
=======
Andalus      (agent orchestration: planning, tools, model routing, budgets, workflows)
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
```

> **SPI Elevation Rule**: When a Aqli SPI is general enough that *any* inference engine
> could implement it, it should be moved to Aljabr. Aqli-specific orchestration
> details stay in Aqli.

---

## Directory Split: `framework/` vs `runtime/`

### `framework/` — Abstractions & Contracts

Contains **only** interfaces, SPIs, abstract base classes, canonical data types, and plugin-api definitions.

**Rules:**
- ✅ May contain: interfaces, abstract classes, enums, records, annotations, constants
- ✅ May depend on: other `framework/` modules, published `tech.kayys.aljabr:*` artifacts
- ❌ Must NOT contain: concrete implementations, I/O, DB access, network calls, hardware-specific code
- ❌ Must NOT depend on: any `runtime/` module

| Gradle Path | Directory | Purpose |
|---|---|---|
| `:core:aqli-core` | `framework/core/aqli-core` | Canonical IR: GData, GTensor, GHandle, GScalar, AqliGraph |
| `:tokenizer:aqli-tokenizer-core` | `framework/core/aqli-tokenizer-core` | Tokenizer (SPI + impls) — SPI to be elevated to `aljabr-spi-tokenizer` |
| `:spi:aqli-spi` | `framework/spi/aqli-spi` | Root SPI (node, plugin, tool, observability contracts) |
| `:spi:aqli-spi-inference` | `framework/spi/aqli-spi-inference` | InferenceRequest/Response — **↑ elevate to `aljabr-spi-inference`** |
| `:spi:aqli-spi-runner` | `framework/spi/aqli-spi-runner` | ModelRunner + AbstractAqliRunner — **↑ elevate to `aljabr-spi-model`** |
| `:spi:aqli-spi-multimodal` | `framework/spi/aqli-spi-multimodal` | Multimodal pipeline SPI |
| `:spi:aqli-spi-plugin` | `framework/spi/aqli-spi-plugin` | Plugin lifecycle SPI — **↑ elevate to `aljabr-spi-plugin`** |
| `:spi:aqli-spi-runtime` | `framework/spi/aqli-spi-runtime` | Runtime management SPI |
| `:spi:aqli-spi-model` | `framework/spi/aqli-spi-model` | Model descriptor SPI |
| `:spi:aqli-spi-audio` | `framework/spi/aqli-spi-audio` | Audio modality SPI |
| `:spi:aqli-spi-image` | `framework/spi/aqli-spi-image` | Image modality SPI |
| `:sdk:aqli-sdk` | `framework/sdk/aqli-sdk` | Public SDK API surface |
| `:sdk:aqli-sdk-api` | `framework/sdk/aqli-sdk-api` | SDK API contracts |
| `:sdk:aqli-sdk-core` | `framework/sdk/aqli-sdk-core` | SDK core logic (no I/O) |
| `:sdk:aqli-sdk-protobuf` | `framework/sdk/aqli-sdk-protobuf` | Protobuf wire format |
| `:plugin:aqli-plugin-core` | `framework/plugin/aqli-plugin-core` | Plugin base API |
| `:plugin:aqli-plugin-kernel-core` | `framework/plugin/aqli-plugin-kernel-core` | Kernel plugin API |
| `:plugin:aqli-plugin-optimization-core` | `framework/plugin/aqli-plugin-optimization-core` | Optimization plugin API |
| `:plugin:aqli-plugin-runner-core` | `framework/plugin/aqli-plugin-runner-core` | Runner plugin API |
| `:observability:aqli-observability` | `framework/observability/aqli-observability` | Metrics/stats SPI |

---

### `runtime/` — Concrete Implementations

Contains all working code that touches the real world: file I/O, HTTP, databases, JNI/JNA, hardware backends, model downloads, KV caches.

**Rules:**
- ✅ May contain: concrete implementations of `framework/` SPIs, I/O, DB, network, JNI
- ✅ May depend on: `framework/` modules, other `runtime/` modules, `tech.kayys.aljabr:*` artifacts
- ❌ Must NOT be depended on by: any `framework/` module

| Gradle Path | Directory | Purpose |
|---|---|---|
| `:runtime:aqli-runtime-core` | `runtime/core/aqli-runtime-core` | Scheduler, executor, KV cache |
| `:adapter:aqli-adapter` | `runtime/adapter/aqli-adapter` | Protocol adapters |
| `:repository:aqli-model-repo-common` | `runtime/repository/aqli-model-repo-common` | Shared repo utilities |
| `:repository:aqli-model-repo-local` | `runtime/repository/aqli-model-repo-local` | Local filesystem model store |
| `:repository:aqli-model-repo-hf` | `runtime/repository/aqli-model-repo-hf` | HuggingFace Hub client |
| `:repository:aqli-model-repo-kaggle` | `runtime/repository/aqli-model-repo-kaggle` | Kaggle dataset client |
| `:repository:aqli-model-database` | `runtime/repository/aqli-model-database` | Quarkus Panache DB persistence |
| `:sdk:aqli-sdk-local` | `runtime/sdk/aqli-sdk-local` | Local SDK provider (CDI beans) |
| `:optimization:aqli-plugin-kv-cache` | `runtime/optimization/aqli-plugin-kv-cache` | KV cache optimization plugin |
| `:runner:gguf:aqli-runner-gguf` | `runtime/runner/gguf/aqli-runner-gguf` | GGUF inference runner |
| `:runner:gguf:aqli-plugin-runner-gguf` | `runtime/runner/gguf/aqli-plugin-runner-gguf` | GGUF runner plugin registration |
| `:runner:onnx:aqli-runner-onnx` | `runtime/runner/onnx/aqli-runner-onnx` | ONNX inference runner |
| `:runner:litert:aqli-runner-litert` | `runtime/runner/litert/aqli-runner-litert` | LiteRT inference runner |
| `backend:*` | `runtime/backend/*` | CPU / CUDA / Metal / ROCm kernels |

---

## Aljabr Boundary

Aqli must **never** declare classes in `package tech.kayys.aljabr.*`. Any such class belongs in the `Families/Aljabr/aljabr` repository.

### Owned by Aljabr (do not duplicate in Aqli)

| Type | Aljabr Module |
|---|---|
| `DefaultTensor`, `Tensor`, `Shape`, `DType`, `DeviceType` | `aljabr-tensor` |
| `ComputeBackend`, `CpuBuffer` | `aljabr-tensor` |
| `MultimodalRequest`, `MultimodalResponse`, `MultimodalContent` | `aljabr-spi-model` |
| `ModalityType`, `MultimodalCapability` | `aljabr-spi-model` |
| `ModelConfig`, `ModelArchitecture`, `ModelRuntimeTraits` | `aljabr-spi-model` |
| `ModelRegistry`, `ModelStatsProvider`, `ResourceMetrics` | `aljabr-spi-model` |
| GGUF parsing utilities | `aljabr-gguf-core`, `aljabr-gguf-converter` |
| Safetensor loading | `aljabr-safetensor-core`, `aljabr-safetensor-spi` |

---

## Enforcement Checklist

Run these checks before merging any PR:

```bash
# 1. No framework module depends on a runtime module
grep -rn 'project(":' framework/ --include="*.kts" \
  | grep -v '//' \
  | grep -E 'runner:|repository:|optimization:|adapter:|runtime:'
# Expect: no output

# 2. No Aqli source declares an Aljabr package
grep -rn '^package tech.kayys.aljabr' --include="*.java" \
  framework/ runtime/
# Expect: no output

# 3. No stale old core:aqli-model-repo-* references
grep -rn 'core:aqli-model-repo' --include="*.kts" .
# Expect: no output

# 4. No shadow/duplicate data-layer imports in runtime
grep -rn 'tech.kayys.aqli.runtime.data' --include="*.java" runtime/
# Expect: no output
```

---

## Change Guide

| What you want to add | Where it goes |
|---|---|
| New inference contract / request-response type | `framework/spi/aqli-spi-inference` or `aqli-spi-multimodal` |
| New tensor or data primitive | `Families/Aljabr/aljabr` |
| New model download source (e.g. S3) | `runtime/repository/aqli-model-repo-s3` |
| New hardware runner (e.g. Vulkan) | `runtime/runner/vulkan/aqli-runner-vulkan` |
| New optimization plugin | `runtime/optimization/aqli-plugin-<name>` |
| New SDK convenience layer | `framework/sdk/aqli-sdk-<name>` (if pure abstraction) or `runtime/sdk/aqli-sdk-<name>` (if uses I/O) |


---

## SDK-First Capability API and Transport Architecture

The AQLI SDK is the canonical **AQLI public API contract**, while application services
are the single source of execution behavior. These responsibilities must remain separate.

### Transport flow

```text
CLI adapter ─┐
REST adapter ├──> AQLI SDK contract / application boundary
gRPC adapter ┘                 |
                               v
                    Shared application services
                               |
               +---------------+----------------+
               |               |                |
          Text capability  Audio capability  Image / Video /
              API              API           Spatial capability APIs
               |               |                |
               +---------------+----------------+
                               |
                      Runtime / model runners
                               |
                         Aljabr framework
```

### Ownership

- **AQLI SDK API:** stable, transport-neutral public requests, responses, capability
  access, and streaming contracts for AQLI clients. It must not contain inference
  orchestration or depend on CLI/REST/gRPC transport types.
- **Application services:** the single implementation path for defaults, validation,
  capability dispatch, orchestration, routing policy, streaming lifecycle, cancellation,
  and use-case error semantics.
- **Capability API modules:** typed requests, responses, options, and contracts owned by
  each capability (text, audio, image, video, spatial/3D, embedding, and future modalities).
  Multimodal task composition must be supported where capabilities can be combined.
- **CLI / REST / gRPC:** input/output adapters only. They map their own representations
  into the same SDK/application semantics and call the same application services.
- **Runtime and runners:** model loading and concrete execution implementations.
- **Aljabr:** general ML/tensor/model and engine-neutral serving abstractions that should
  be reusable beyond AQLI.

### Important distinction: AQLI SDK versus Aljabr SPI

The AQLI SDK is the canonical public contract for consumers of AQLI. It is not a reason
to duplicate general inference-engine contracts that belong in Aljabr. If a contract is
engine-neutral and reusable by any compliant inference engine, evaluate it for elevation
to Aljabr. AQLI-specific client ergonomics and application use-case contracts remain in
AQLI.

### Request migration

The existing `AqliClient.GenerationRequest` is a small public text-generation request.
The existing `InferenceRequest` in `aqli-spi-inference` is a richer internal execution
request with messages, tools, streaming, provider/plugin selection, context, metadata,
attachments, a generic parameter map, and a deprecated native `MemorySegment` handle.

Do not rename the SPI request into the public SDK request or expose its execution details
as the permanent public contract. Keep it as an internal execution model during migration.
Define a transport-neutral SDK envelope with typed capability task payloads, then use one
application-layer mapper to translate it into the internal execution SPI. Preserve existing
SDK callers and REST/gRPC wire compatibility through explicit adapters while migrating.

Avoid a flat request containing every modality's parameters and avoid untyped parameter
maps as the long-term public contract. Compatibility maps may remain temporarily only with
documented ownership, validation, and a migration/removal plan.

Provider-specific operations follow the same typed-capability rule. For example,
`HuggingFacePullRequest` owns repository include patterns and task classification, while
`ModelPullRequest` remains provider-neutral. It also preserves optional repository architecture and metadata for manifest classification and provenance. CLI, REST, gRPC, and programmatic adapters map
provider-specific wire/CLI options into that SDK capability contract rather than calling a
repository implementation directly or silently dropping options. REST uses `format`,
`includePatterns`, and `taskType`; gRPC uses `format`, `include_patterns`, and `task_type`
with additive protobuf fields. Other providers continue through the generic pull request.

`RunCommand` automatic Hugging Face preparation follows the same rule: it calls the SDK's
`HuggingFaceModelOperations` contract rather than injecting `HuggingFaceRepository` into
the CLI. The command retains only local-index refresh and terminal progress presentation.

### Module introduction and parity

Introduce capability API/core/runner modules incrementally, reusing current modules and
SPIs where possible. Do not create empty modules or a separate CLI module for every
capability without a real packaging/dependency boundary. Begin with stable, actively used
capabilities; add video and spatial/3D contracts as their use cases mature.

CLI, REST, and gRPC conformance tests must compare normalized application requests and
outcomes rather than raw wire representations. Cover defaults, validation, model and
capability selection, error semantics, streaming order/termination, cancellation,
resource cleanup, metadata/usage, and multimodal behavior.

The detailed migration plan and acceptance criteria are maintained in
`docs/architecture/sdk-first-capability-architecture.md`. Repository-level agent rules
are maintained in `AGENTS.md`.


## Pluggable CLI run capabilities

`RunCommand` is a thin command adapter and orchestration boundary. It must not become
the owner of audio, image, video, spatial/3D, embedding, or other capability-specific
options and request semantics.

The CLI-only extension contract lives in `:cli:aqli-cli-spi`:

- `RunCapabilityProvider` is discovered with Java `ServiceLoader`.
- `RunCapability` contributes Picocli options and validates parsed CLI input.
- `RunCapabilityRegistry` provides deterministic discovery, lookup, option registration,
  and validation, and rejects duplicate or inconsistent capability IDs.
- Provider registration uses
  `META-INF/services/tech.kayys.aqli.cli.spi.run.RunCapabilityProvider`.

This SPI is intentionally allowed to depend on Picocli because it is an adapter extension
point, not an SDK or domain capability contract. SDK capability APIs remain transport
neutral and own typed request/response semantics. CLI capability adapters must map to
those canonical SDK contracts; they must not create a second generic request map.

The registry is discovery and composition infrastructure only. It does not select
backends, execute inference, or define API semantics. Runtime remains responsible for
backend selection and execution. Optional capability provider modules should be included
only in distributions that need them.

The first SPI increment deliberately defines option contribution and validation only.
Typed request contribution will be added alongside the canonical SDK capability payloads
and shared application mapper, rather than prematurely introducing an untyped request
sink or exposing internal `InferenceRequest` as the public API.


### Quarkus/Picocli lifecycle integration

Dynamic run options are contributed while producing the Quarkus-managed Picocli
`CommandLine`, using `PicocliCommandLineFactory`. The configuration locates the
existing `run` subcommand and applies registry contributions to its `CommandSpec`
before parsing begins. This preserves Quarkus' CDI-aware command instantiation and
the annotated top-level command hierarchy.

After parsing, a CDI observer receives the `CommandLine.ParseResult`, walks the
selected command chain, and invokes registry validation only for the `run` command.
Do not add provider discovery or modality-specific lifecycle logic to `RunCommand`.

## Current implementation versus target architecture

The architecture above describes both current ownership and the intended migration direction. They must not be conflated.

- AQLI still contains AQLI-owned SPI and compatibility modules. The long-term goal of elevating engine-neutral contracts to Aljabr is incremental; do not delete or bulk-migrate current AQLI contracts until each contract has an Aljabr owner, a compatible published API, migrated consumers, and tests.
- The `framework/` directory is a target organizational boundary, not proof that every existing source file inside it is already a pure contract. Audit implementation classes and dependencies module by module.
- SDK API, SDK core, compatibility façades, and runtime providers have distinct roles. Use the SDK-first capability architecture and current module APIs to identify the canonical path; do not infer ownership from a repeated class name.
- Gradle project inclusion and source-set configuration determine what is actually built. A directory, source file, README, or architecture diagram alone does not establish that a module is active or supported.
- Treat proposed modules and migration tables as direction, not a mandate to create every listed module immediately. Prefer existing cohesive capability modules and introduce new boundaries only when independent ownership, dependency isolation, publication, or lifecycle warrants them.

Before changing a boundary, inspect the current Gradle graph, actual source sets, published artifact coordinates, service registrations, and consuming applications. Record any remaining migration gap rather than presenting the target as already complete.

<<<<<<< HEAD
=======


## Andalus integration boundary

Andalus is the neutral agent and application-level model orchestration foundation. It owns cross-provider provider/model selection, capability matching, routing modes, application-level policies and budgets, and multi-model workflow planning. AQLI is an optional inference/serving execution backend, not the cross-provider router.

AQLI owns runtime-local model inventory and artifact lifecycle, model loading/unloading, exact-model inference execution, admission/scheduling/batching, streaming/cancellation, hardware/device execution and runtime telemetry. It reports verified model/runtime capabilities, availability, constraints and usage to Andalus. If the resolved model cannot execute, AQLI returns a structured error rather than silently substituting another model.

Aljabr remains the owner of reusable tensor, numerical, model and compute primitives. Neither AQLI nor Aljabr takes over Andalus's application-level model orchestration. See [Andalus Model Orchestration Integration](docs/architecture/ANDALUS_MODEL_ORCHESTRATION_INTEGRATION.md).
>>>>>>> ae628d9355b8447c94c932af169c356c727d6732
