# Mobile capability manifest generation

The mobile builder generates `assets/aqli_edge_capability.json` in the
`aqli_edge` plugin using `scripts/generate-mobile-capability-manifest.py`.

## Execution format policy

- LiteRT and ONNX are the only execution formats accepted by the default
  mobile builder.
- Safetensors is represented as `import-only`; it is not passed to native
  inference runtime selection.
- GGUF is represented as `deferred` and rejected as a mobile execution target.
- The default execution targets are `litert,onnx`.

Set `MOBILE_FORMAT_TARGETS` (or `FORMAT_TARGETS`) to select LiteRT and/or ONNX.
Selecting Safetensors emits an informational message but does not enable an
execution backend. Selecting GGUF is ignored with a deferral message. Unknown
formats and an empty execution-backend selection fail the build.

## Generated readiness semantics

The generator is deliberately conservative:

- Backend `linked` reflects discovery of a native runtime library.
- Backend `packaged` reflects the presence of the discovered runtime artifact
  in the builder's packaging inputs.
- Backend `verified` remains false until backend-specific runtime smoke tests
  are wired into the build.
- Operation declarations are derived from configured mobile features.
- Speech, vision, embeddings, and function-calling remain declared but not
  available/runnable until their native adapters and compatible model paths
  are verified.
- Text generation can be marked runnable only when explicitly enabled and the
  selected backend is both linked and packaged. It is not marked verified or
  offline-tested by this generator.

The manifest is target-scoped to the host runtime build in this iteration.
Android packaging readiness continues to be reported separately in
`aqli_edge_build.json`; target-specific Android/iOS manifest generation is a
follow-up, not inferred from host linkage.

## Reproducibility and privacy

Build metadata paths are relative to the plugin package or reduced to artifact
basenames. Do not add machine-specific absolute paths, local home directories,
or SDK installation paths to committed metadata.

## Tests

Run:

```bash
python -m unittest discover -s scripts/tests -p "test_mobile_capability_manifest.py" -v
bash -n scripts/build-mobile-runtime.sh
```
