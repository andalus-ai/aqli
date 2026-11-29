# AQLI Integration with Andalus Model Orchestration

**Status:** Approved architectural boundary; implementation is incremental  
**Owner:** AQLI  
**Related architecture:** [Andalus Model Orchestration](https://github.com/andalus-ai/andalus/blob/main/docs/architecture/MODEL_ORCHESTRATION.md)

## 1. Purpose

AQLI is an inference and serving runtime built on Aljabr. It is an execution backend that can be selected and invoked by Andalus. Andalus owns cross-provider, application-level model orchestration; AQLI owns the operational work required to make AQLI-hosted models available and execute them reliably.

AQLI must remain independently useful through embedded APIs, SDK, CLI, and serving endpoints. Integration with Andalus must not make AQLI dependent on Andalus.

## 2. Responsibility split

| Concern | Andalus | AQLI |
|---|---|---|
| Cross-provider provider catalog | Owner | Reports AQLI endpoint/runtime identity |
| Application-facing model catalog and aliases across providers | Owner | Exposes AQLI-hosted model inventory/metadata |
| Capability taxonomy and task requirement matching | Owner | Declares verified model/runtime support |
| Cross-provider automatic model routing | Owner | Not responsible |
| Explicit provider/model pinning semantics | Owner | Executes the resolved AQLI target or returns precise errors |
| Organization/application/session budgets | Owner | Reports usage and enforces local safety/admission limits |
| Application-level quality/cost/privacy policy | Owner | Supplies technical facts and enforces local deployment/security policy |
| Local model repository, download/cache and artifact lifecycle | — | Owner |
| Model load/unload/warmup and runtime lifecycle | — | Owner |
| Local inference scheduling, batching, admission and resource management | — | Owner |
| Concrete inference execution and streaming | — | Owner |
| Tensor, numerical and reusable model primitives | Aljabr | Consumes Aljabr |
| Cross-application agent workflow/DAG | Andalus | Not responsible |

The same word may appear at both layers without implying duplicate ownership. Andalus's registry is the federated application-facing catalog; AQLI's registry/repository is the runtime-local inventory and lifecycle authority. Andalus's router selects an execution target; AQLI's scheduler schedules admitted inference work within its own runtime.

## 3. What AQLI must expose to Andalus

AQLI should provide a stable adapter-facing integration surface (direct Java integration where appropriate, plus remote transport adapters where deployment requires them) that can expose:

- Runtime/provider identity, endpoint and deployment metadata.
- Available model identifiers, immutable revision/version where available, and lifecycle state.
- Verified model capabilities, supported input/output modalities, context/output limits and feature constraints.
- Runtime capabilities such as streaming, batching, constrained decoding, cancellation and supported tensor/device types.
- Technical resource requirements and observed capacity (memory, device, concurrency, throughput) where available.
- Health/readiness and model availability; distinguish unloaded, loading, ready, degraded and unavailable.
- Typed inference invocation, streaming, cancellation and structured errors.
- Normalized usage measurements (tokens, audio duration, image/video units, compute time, or other task-specific units), latency and execution metadata.
- Model load/unload/warmup and local operational controls through AQLI's own authorized management surface, not through an untrusted model-task request.

Capability declarations must be evidence-based and versioned. A model-family label is not proof of a capability. Distinguish model support from runtime support and preprocessing/postprocessing support.

## 4. What stays in AQLI

AQLI retains ownership of:

1. Model repositories, downloads, artifact verification, local cache and artifact provenance.
2. Model loading, initialization, warmup, unload, memory residency and lifecycle state.
3. Runtime-specific model resolution from an already selected AQLI model identity.
4. Inference execution, streaming, cancellation and resource cleanup.
5. Runtime-local admission control, scheduling, batching, queueing and concurrency.
6. Hardware/device selection and execution-provider details within the AQLI deployment.
7. Runtime health, readiness, metrics, logs and operational telemetry.
8. Local security controls, authentication, authorization, quotas and safety ceilings.
9. AQLI SDK/CLI/REST/gRPC transport parity and backward compatibility.

AQLI may apply local admission controls or reject an invocation that cannot safely execute. It must return a structured reason so Andalus can apply its own retry/fallback policy. AQLI must not silently execute a different model than the resolved identity supplied by Andalus.

## 5. What must not migrate into AQLI

Do not add AQLI-owned implementations of:

- Cross-provider provider/model registries.
- Application-wide capability taxonomy or candidate ranking.
- Cross-provider model selection or routing policy.
- Application/project/agent/session budget allocation and reservation.
- Cross-application model workflow planning or DAG execution.
- Application-specific browser, desktop, coding, analytics, video-editing or personal-agent workflows.

Do not make AQLI depend on Andalus. The integration is an adapter relationship, not a dependency inversion that makes either runtime mandatory for the other.

## 6. Aljabr boundary

AQLI consumes Aljabr's canonical engine-neutral contracts and reusable ML/compute primitives. Keep tensor operations, numerical kernels, model representations, tokenizer primitives, and general model execution abstractions in Aljabr when they are reusable outside AQLI.

AQLI owns serving lifecycle and runtime policy, not a competing copy of Aljabr primitives. Do not move serving concerns into Aljabr merely to make the inference API look uniform.

## 7. Reference integration

```mermaid
flowchart TB
  APP["Applications"]
  ANDALUS["Andalus: policy, budgets, capability routing, workflow"]
  AQLI_ADAPTER["Andalus AQLI execution adapter"]
  AQLI["AQLI: serving runtime and local model lifecycle"]
  REPO["Model repositories / artifact cache"]
  SCHED["Admission / scheduler / batching"]
  RUNNER["Model runners and inference"]
  ALJABR["Aljabr: tensor, model and compute primitives"]
  APP --> ANDALUS --> AQLI_ADAPTER --> AQLI
  AQLI --> REPO
  AQLI --> SCHED --> RUNNER --> ALJABR
  AQLI --> AQLI_ADAPTER
```

## 8. Invocation and feedback sequence

```mermaid
sequenceDiagram
  participant A as Andalus
  participant R as AQLI Adapter
  participant Q as AQLI Runtime
  participant M as Model Runner
  A->>R: Resolved provider/model + typed task + limits
  R->>Q: Invoke exact AQLI model identity
  Q->>Q: Validate local policy, readiness and admission
  Q->>M: Execute inference
  M-->>Q: Output + runtime usage
  Q-->>R: Result / stream + usage + model identity
  R-->>A: Normalized result and telemetry
  Note over Q,A: If unavailable or rejected, return a structured error; do not silently substitute a model.
```

## 9. Contract and compatibility requirements

- Reuse canonical Aljabr inference request/response/stream contracts where they are the engine-neutral owner; keep AQLI SDK contracts for AQLI client ergonomics and typed capability APIs.
- Keep the Andalus integration adapter thin. It maps Andalus's resolved invocation to AQLI's supported SDK/runtime contract; it must not duplicate inference or model lifecycle logic.
- Preserve requested and actual model identity, revision, capability declaration version, usage units, latency, runtime and structured failure metadata.
- Never accept caller-supplied tenant identity as a substitute for authenticated AQLI security context.
- Keep provider credentials and endpoint secrets outside model descriptors and invocation payloads.
- Add contract tests for exact-model execution, unsupported capability, unavailable/unloaded model, admission rejection, cancellation, streaming, usage reporting, and no-silent-substitution behavior.
- Test both embedded and remote AQLI integration where supported. The Andalus adapter must not import AQLI implementation internals.

## 10. Implementation sequence

1. Audit current AQLI model registry, repository, SDK, runtime scheduler and Aljabr contracts against this ownership table.
2. Define a runtime capability/availability descriptor and normalized usage/error response only where an existing public contract does not already provide it.
3. Expose model inventory and readiness through a stable AQLI API/adapter.
4. Ensure inference invocation honors the exact resolved model identity and returns structured rejection rather than substituting.
5. Add the Andalus-facing adapter in the appropriate integration project/repository; do not add an Andalus dependency to AQLI.
6. Add contract and compatibility tests, then document embedded and remote deployment profiles.

This is a boundary and integration plan, not a claim that the adapter or all listed APIs already exist.
