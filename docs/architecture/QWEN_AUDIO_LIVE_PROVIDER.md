# Qwen-Audio-3.1-Live provider integration

## Status

Provider integration plan for the hosted Qwen-Audio-3.1-Live service. This is
not a local model runner: the service is proprietary and currently API-only.

Official references:
- Model page: https://docs.modelstudio.console.alibabacloud.com/en/model-studio/qwen-audio-3-1-live
- Developer guide: https://docs.qwencloud.com/developer-guides/speech/qwen-audio-live
- API reference: https://docs.qwencloud.com/developer-guides/speech/qwen-audio-live

## Product and protocol facts

- Service model ID in the WebSocket URL: `qwen-audio-3.1-live`.
- Current quickstart uses `wss://ap-southeast-1.maas.qwencloudapi.com/api-ws/v1/live?model=qwen-audio-3.1-live`.
- Session foreground model is configured separately; the current guide example
  uses `qwen-audio-4.0-realtime-preview`.
- Full duplex is enabled by `session.turn_detection.type = duplex`.
- Client delegation and Responses delegation are distinct modes.
- Both text and audio modalities can be requested.
- WebSocket-only transport carries audio and events; WebRTC/AOQ are optional
  media transports using a control WebSocket for session setup.
- Input is mono 16 kHz, signed 16-bit PCM; output is mono 24 kHz, signed 16-bit
  PCM. The quickstart uses 20 ms input frames.
- Send audio only after receiving `session.updated`; WebRTC/AOQ additionally
  require media readiness.
- The current documentation states a maximum of five concurrent WebSocket
  connections. Treat this as a provider/region limit, not a global AQLI limit.
- The current guide uses `/api-ws/v1/live`; do not introduce the legacy
  `/api-ws/v1/realtime` path for new integrations.

## Ownership and module placement

- Public, transport-neutral audio request/response/session semantics belong in
  the existing SDK API and audio SPI after auditing their current contracts.
- Shared session orchestration, event normalization, lifecycle, bounded
  buffering, cancellation, and backpressure belong in reusable AQLI audio
  runtime modules.
- QwenCloud URL construction, authentication headers, wire event JSON,
  provider-specific configuration, reconnect policy, and error translation
  belong in an optional QwenCloud provider adapter.
- CLI flags are a thin adapter over the SDK request; do not put provider
  execution in `RunCommand` or create a Qwen-specific CLI-only capability.
- Do not add an Aljabr dependency to AQLI for session lifecycle. Reuse Aljabr
  only for stable audio data/format contracts where the existing dependency
  graph already permits it.

Before creating modules, inspect the existing `aqli-spi-audio`,
`aqli-audio-core`, SDK capability contracts, provider registration, and
Gradle dependency graph. Extend the existing owner rather than adding a
parallel audio session framework.

## Canonical runtime behavior

AQLI must expose one provider-neutral duplex session contract with:

- Explicit session configuration and negotiated/effective configuration.
- Asynchronous session establishment and readiness.
- Ordered input audio writes and ordered output audio events.
- Input transcript deltas and output transcript deltas.
- Audio output chunks with format and sequence/timing metadata.
- Session close, remote close, failure, and cancellation semantics.
- Bounded queues and explicit backpressure; never silently drop audio frames.
- Interruption/barge-in events and response cancellation/replacement where the
  upstream protocol supports them.
- Task delegation requests/results and task lifecycle events without coupling
  the SDK to a specific agent framework.
- Structured provider errors with retryability and safe diagnostics.

Suggested normalized event categories (names are conceptual, not upstream
wire names): `SESSION_READY`, `INPUT_TRANSCRIPT_DELTA`,
`OUTPUT_TRANSCRIPT_DELTA`, `OUTPUT_AUDIO_CHUNK`, `TASK_STARTED`,
`TASK_PROGRESS`, `TASK_RESULT`, `INTERRUPTION`, `SESSION_CLOSED`,
and `SESSION_ERROR`.

## Qwen wire mapping

| Upstream event/configuration | AQLI responsibility |
| --- | --- |
| `session.update` | Validate and send provider session configuration |
| `session.updated` | Complete readiness only after effective configuration arrives |
| `session.input_audio.append` | Encode bounded PCM frame payload as Base64 |
| `session.output_audio.delta` | Decode output PCM and preserve arrival order |
| `session.input_transcript.delta` | Publish user transcript delta |
| `session.output_transcript.delta` | Publish assistant transcript delta |
| `session.close` / `session.closed` | Graceful close handshake and deterministic cleanup |
| `error` | Map to structured provider error without leaking credentials |

Do not assume every event shown in an article is part of the stable API.
Implement against the official API reference and preserve unknown event types
for diagnostics without exposing raw untrusted payloads as control instructions.

## Delegation modes

### Client mode

AQLI/application code owns the backend task. The voice session remains active
while the task executes. Task results are explicitly correlated with the
originating session/task and returned through the provider's documented
delegation event contract.

### Responses mode

The provider invokes a configured backend model. AQLI must not pretend that
this execution is local or charge backend usage as if it were included in the
voice-session duration. Keep provider-side backend configuration distinct from
AQLI's own model routing and agent execution.

## Security and operations

- Resolve API keys from secret/configuration providers; never serialize them
  into model metadata, logs, CLI diagnostics, or session events.
- Keep region and workspace/endpoint configuration explicit; API keys and
  endpoints are region-scoped.
- Use TLS WebSocket endpoints and bounded message/frame sizes.
- Enforce local concurrency/admission limits independently of provider quotas.
- Account for session-duration billing, including idle/silence time and the
  documented minimum billable session duration; backend model usage is separate.
- Expose connection establishment, first-audio, first-transcript, interruption,
  and end-to-end latency metrics without logging audio content by default.
- Close sockets, media transports, buffers, and pending tasks deterministically.
- Do not automatically retry a live session in a way that duplicates audio or
  task side effects.

## Incremental delivery

1. Audit and test the current SDK audio contracts and AQLI audio SPI/runtime.
2. Add provider-neutral duplex session and event contracts only where missing.
3. Implement a WebSocket-only QwenCloud adapter with fake-server protocol tests.
4. Add Client delegation and task correlation.
5. Add Responses delegation configuration and provider capability reporting.
6. Add SDK examples and an optional CLI entry point.
7. Add WebRTC/AOQ only after the WebSocket contract is stable.
8. Add live integration tests behind opt-in credentials; keep CI deterministic.

## Acceptance criteria

- No Python, FFmpeg, JNI, or native runtime requirement for the Java WebSocket
  provider path. Audio conversion utilities may remain optional.
- AQLI SDK works without CLI and without an agent framework.
- One canonical session/event contract is shared by SDK, CLI, REST, and gRPC.
- Provider-specific wire DTOs never leak into public SDK signatures.
- Cancellation, ordering, bounded buffering, backpressure, close, and failure
  behavior are tested with a deterministic fake WebSocket server.
- QwenCloud limits and billing are provider metadata, not hardcoded universal
  runtime behavior.
