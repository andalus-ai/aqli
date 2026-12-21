# Mobile edge capability and runtime profile contract

**Status:** Architecture contract for the AQLI-generated `aqli_edge` runtime profile.  
**Schema:** `mobile-edge-runtime-profile-v1.schema.json`  
**Scope:** Offline-first mobile and edge inference across audio, speech, language, vision, embeddings, and multimodal tasks.

## 1. Ownership and generation

The AQLI builder is the source of truth for generated mobile runtime profiles. The Flutter plugin consumes the generated profile; it must not maintain a separately edited copy of builder-owned capabilities.

The generation path is:

```text
AQLI builder selection and build configuration
  -> mobile runtime build
  -> generated runtime profile + build evidence
  -> aqli_edge Dart/native runtime
  -> Alhambra capability adapters
```

The runtime profile describes what a build declares and packages. It is not a per-model manifest and does not replace model-specific compatibility checks.

## 2. Keep four concepts independent

- **Task/capability:** what the application wants to do (ASR, TTS, text generation, function calling, VAD, vision, embeddings, multimodal).
- **Artifact format:** how model artifacts are stored (LiteRT/TFLite, LiteRT-LM package, ONNX, Safetensors).
- **Execution backend:** what executes the artifact (LiteRT, LiteRT-LM, ONNX Runtime).
- **Platform packaging:** which backend libraries and adapters are actually packaged for a target OS and ABI.

A format declaration is not proof of an execution backend. A linked host library is not proof of a packaged Android/iOS runtime. A packaged backend is not proof that a particular model/task is runnable.

Safetensors is an import/interchange format in the initial mobile scope. It is not a mobile execution backend. A Safetensors artifact may only become runnable after an explicit, validated conversion/import pipeline produces a supported runtime artifact. GGUF is deferred from the initial mobile profile and must not be selected by the default mobile build.

## 3. Priority execution paths

1. LiteRT for supported on-device tensor/task models.
2. LiteRT-LM for supported generative language-model packages, including FunctionGemma only after its exact model packaging and tool-call output contract are validated.
3. ONNX Runtime for models whose operators, preprocessing, postprocessing, and task adapter are verified.

The builder may build or package both LiteRT and ONNX Runtime. It must report them independently per platform and ABI. Do not claim arbitrary Whisper, TTS, vision, or embedding models are compatible merely because ONNX Runtime is present.

## 4. Capability status semantics

Statuses are monotonic evidence levels, not synonyms:

- `declared`: the builder/profile names the capability.
- `available`: required runtime and model artifacts are present.
- `compatible`: model, task, backend, platform, ABI, and runtime versions match.
- `runnable`: the concrete adapter can execute the operation.
- `verified`: automated tests or device verification prove the declared path.

A build must not promote a capability to `runnable` or `verified` based only on a linked library, selected build flag, or API enum. Streaming is a separate capability property and must be established for the specific operation.

## 5. Offline-first guarantees

- Installed models execute without network access.
- No silent cloud fallback is permitted. Remote execution is a separate explicit application policy.
- Model download/import, checksum verification, validation, atomic installation, load/warm/release, and removal are local lifecycle operations.
- Audio, image, prompt, transcript, and embedding data remain on device unless an explicit user/application action exports them.
- Resource admission considers memory, storage, ABI, accelerator availability, and thermal state.
- Runtime errors and capability block reasons are inspectable offline.

## 6. Model-specific compatibility remains mandatory

A future per-model manifest must identify the task, artifact format, backend requirement, artifact files and checksums, tokenizer/vocabulary assets, input/output tensor contract, preprocessing/postprocessing, sample rate and audio layout where relevant, streaming behavior, platform constraints, and model/runtime version compatibility.

Examples:
- Whisper requires its concrete model variant, frontend/features, tokenizer, decoder behavior, timestamps, and streaming/chunking strategy.
- TTS requires text normalization/tokenization, acoustic/vocoder path, sample rate, speaker/voice contract, and output audio format.
- FunctionGemma requires a compatible LiteRT-LM package plus structured tool-call parsing, schema validation, and an application permission boundary. Model output never directly authorizes a tool.
- EmbeddingGemma belongs to embeddings/retrieval, not STT or TTS.

## 7. Compatibility and migration

The existing `runtimeTarget`, `pluginPath`, `modelFormats`, `mobileFeatures`, and `modelSidecarFiles` fields remain readable during migration. The new profile uses `schemaVersion`, `artifactFormats`, `executionBackends`, `capabilities`, and `platforms`.

Consumers should:
1. Prefer the versioned fields when present.
2. Read legacy fields as compatibility aliases during the migration window.
3. Treat absent execution evidence as unknown, never as runnable.
4. Reject unsupported future major schema versions with an actionable diagnostic.
5. Keep generated profile and build evidence deterministic and free of machine-specific absolute paths.

## 8. Implementation gates

- Add schema validation to the builder and fixture tests.
- Generate profile and build evidence from the same resolved build facts.
- Derive platform packaging from validated copied native libraries, not source-directory existence.
- Add task/backend/model compatibility checks before model load.
- Add offline-mode tests that deny network access during inference.
- Verify each claimed capability on real supported device/ABI combinations before publishing it as verified.

This contract does not claim that any additional speech, LLM, vision, or embedding model is currently runnable. Those claims require model-specific adapters and test evidence.
