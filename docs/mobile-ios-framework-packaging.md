# iOS native runtime framework packaging

The iOS builder accepts prebuilt **dynamic** XCFrameworks for LiteRT and ONNX Runtime.
It validates the XCFramework metadata and every iOS slice before staging artifacts
under `aqli_edge/ios/Frameworks`.

## Inputs

Run on macOS with Xcode command-line tools, Python 3, `plutil`, `lipo`,
`file`, `otool`, and `ditto` available:

```bash
AQLI_MOBILE_PLUGIN_DIR=/path/to/aqli_edge \
AQLI_EDGE_IOS_LITERT_XCFRAMEWORK=/path/to/LiteRt.xcframework \
AQLI_EDGE_IOS_ONNX_XCFRAMEWORK=/path/to/onnxruntime.xcframework \
  ./scripts/package-mobile-ios-frameworks.sh
```

At least one backend input is required. Both device arm64 and simulator arm64
slices must exist. Every iOS slice must be a dynamic framework/library because
the current native bridge resolves runtime libraries dynamically. Static
XCFrameworks are rejected rather than copied into a bundle that cannot be
loaded by the existing `dlopen` path.

## Deliberate readiness boundary

The generated `assets/aqli_edge_ios_package.json` is a packaging report, not a
runtime capability manifest. It sets `runtimeLinked`, `runnable`,
`verified`, and `offline` to false. Staging a framework does not prove that
the native loader found it, that the C adapter can execute a model, or that
inference works in airplane mode.

The next native integration step must resolve each staged framework's actual
binary path, load it through the C runtime, verify required symbols and version
compatibility, and run device/simulator model tests before the capability
manifest may advertise execution.
