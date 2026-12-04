# Local full-duplex audio runtime and Qwen model integration

## Scope

This work targets local execution only. Do not add QwenCloud, DashScope,
Alibaba Cloud Model Studio, hosted WebSocket providers, API keys, remote
billing, or cloud transport adapters.

## Model feasibility and naming

The referenced `qwen-audio-3.1-live` is documented as a hosted service and
must not be represented as a local checkpoint. A local implementation under
that exact identity requires official downloadable weights,
architecture/configuration, tokenizer/codec assets, and a reproducible local
inference path.

The open-weight local target is `Qwen/Qwen3-Omni-30B-A3B-Instruct`, a distinct
Thinker–Talker model family with text/audio/video input and text/audio output.
Its official model card describes low-latency streaming responses and natural
turn-taking. This is suitable for local audio perception and speech generation
work, but is not automatically equivalent to Qwen-Audio-3.1-Live. Simultaneous
input/output, interruption, and true full-duplex behavior must be validated
against the local implementation before being exposed as supported.

References:
- https://docs.qwencloud.com/models/qwen-audio-3-1-live
- https://huggingface.co/Qwen/Qwen3-Omni-30B-A3B-Instruct
- https://huggingface.co/Qwen/Qwen3-Omni-30B-A3B-Instruct/resolve/main/config.json

## Ownership

- **Aljabr** owns model architecture, audio perception/generation, tokenizer,
  codec, weights, tensor execution, and backend integration.
- **AQLI** owns local runtime/session orchestration, streaming I/O, scheduling,
  cancellation, backpressure, lifecycle, and deployment.
- **Tafkir** owns optional training/fine-tuning/adaptation/evaluation workflows.
- AQLI depends on Aljabr public APIs; Aljabr never depends on AQLI.

## Repository audit before implementation

Inspect and extend existing owners:
- `framework/spi/aqli-spi-audio`
- `runtime/audio/aqli-audio-core`
- canonical SDK capability contracts and registry
- existing streaming/async/cancellation primitives
- current Aljabr Qwen3-Omni model module and Aljabr audio/speech SPIs

Do not create a parallel audio framework or put implementation in CLI command
classes. Keep the SDK canonical; CLI, REST, and gRPC are adapters.

## Local runtime capabilities

Expose provider-neutral local audio capabilities only when backed by an actual
model/runtime implementation:

- Audio input ingestion with explicit format and bounded buffering.
- Audio perception/transcription events when supported by the selected model.
- Generated speech/audio chunks when supported by the selected model.
- Chunk ordering, timestamps, cancellation, and deterministic resource cleanup.
- Backpressure and bounded queues; never silently drop frames.
- Session lifecycle and structured failures.
- Optional turn detection and interruption handling only where supported by
  the model's causal/streaming architecture.

Keep task/tool delegation in AQLI's generic agent/task orchestration layer, not
in Aljabr model classes. Do not claim the model can listen and speak
simultaneously unless verified by local end-to-end tests.

## Delivery sequence

1. Audit current AQLI audio SPI/runtime and SDK capability boundaries.
2. Audit Aljabr Qwen3-Omni local inference completeness and publish an explicit
   model capability descriptor (input/output modalities, tasks, streaming
   support, causal behavior, constraints).
3. Add only missing provider-neutral local audio session contracts to the
   existing AQLI audio SPI/runtime.
4. Implement local adapter wiring Aljabr model inference to AQLI streaming
   lifecycle; no network transport.
5. Add bounded queues, cancellation, event ordering, and latency metrics.
6. Add SDK examples and capability-based CLI integration without bloating
   `FeatureCommand` or creating a Qwen-only execution path.
7. Add deterministic tests with local fixtures; hardware acceleration tests
   remain backend-specific and opt-in where required.

## Acceptance criteria

- No cloud SDK, endpoint, credentials, WebSocket, or remote service dependency.
- Model weights are loaded and inference executes locally.
- SDK is usable without CLI.
- One canonical audio/session contract is reused by SDK and all adapters.
- Capability reporting distinguishes offline, chunked streaming, and true
  full-duplex behavior.
- No false compatibility claim between Qwen3-Omni and Qwen-Audio-3.1-Live.
- Tests cover ordering, backpressure, cancellation, resource cleanup, and
  model-specific supported tasks.
