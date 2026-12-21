#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PLUGIN_DIR="${AQLI_MOBILE_PLUGIN_DIR:-$ROOT_DIR/../aqli_edge}"
FRAMEWORK_DIR="$PLUGIN_DIR/ios/Frameworks"
REPORT_PATH="${AQLI_EDGE_IOS_PACKAGE_REPORT:-$PLUGIN_DIR/assets/aqli_edge_ios_package.json}"
LITERT_XCFRAMEWORK="${AQLI_EDGE_IOS_LITERT_XCFRAMEWORK:-}"
ONNX_XCFRAMEWORK="${AQLI_EDGE_IOS_ONNX_XCFRAMEWORK:-}"

fail() {
  echo "ERROR: $*" >&2
  exit 1
}

require_tool() {
  command -v "$1" >/dev/null 2>&1 || fail "Required tool not found: $1"
}

[[ "$(uname -s)" == "Darwin" ]] || fail "iOS framework packaging must run on macOS"
require_tool python3
require_tool plutil
require_tool lipo
require_tool file
require_tool otool
require_tool ditto

[[ -d "$PLUGIN_DIR/ios" ]] || fail "Aqli Edge iOS plugin directory not found: $PLUGIN_DIR"
[[ -n "$LITERT_XCFRAMEWORK" || -n "$ONNX_XCFRAMEWORK" ]] || fail "Set at least one of AQLI_EDGE_IOS_LITERT_XCFRAMEWORK or AQLI_EDGE_IOS_ONNX_XCFRAMEWORK"

validate_xcframework() {
  local name="$1"
  local source="$2"
  local plist="$source/Info.plist"
  [[ -d "$source" ]] || fail "$name XCFramework directory not found: $source"
  [[ -f "$plist" ]] || fail "$name XCFramework is missing Info.plist: $plist"
  plutil -lint "$plist" >/dev/null || fail "$name XCFramework Info.plist is invalid: $plist"

  python3 - "$plist" "$name" <<'PY'
import plistlib, sys
path, name = sys.argv[1:]
with open(path, "rb") as stream:
    info = plistlib.load(stream)
libraries = info.get("AvailableLibraries", [])
if not libraries:
    raise SystemExit(f"{name}: XCFramework has no AvailableLibraries entries")
device = any(x.get("SupportedPlatform") == "ios" and not x.get("SupportedPlatformVariant") and "arm64" in x.get("SupportedArchitectures", []) for x in libraries)
simulator = any(x.get("SupportedPlatform") == "ios" and x.get("SupportedPlatformVariant") == "simulator" and "arm64" in x.get("SupportedArchitectures", []) for x in libraries)
if not device or not simulator:
    raise SystemExit(f"{name}: require iOS arm64 device and iOS Simulator arm64 slices")
for entry in libraries:
    if entry.get("SupportedPlatform") != "ios":
        continue
    if not entry.get("LibraryIdentifier") or not entry.get("LibraryPath"):
        raise SystemExit(f"{name}: malformed AvailableLibraries entry: {entry}")
    if not entry.get("SupportedArchitectures"):
        raise SystemExit(f"{name}: missing SupportedArchitectures: {entry}")
PY

  while IFS='|' read -r identifier library_path declared_architectures; do
    local binary kind actual_architectures arch
    binary="$source/$identifier/$library_path"
    if [[ "$library_path" == *.framework ]]; then
      local framework_plist executable
      framework_plist="$binary/Info.plist"
      [[ -f "$framework_plist" ]] || fail "$name framework is missing Info.plist: $binary"
      executable="$(/usr/libexec/PlistBuddy -c 'Print :CFBundleExecutable' "$framework_plist")"
      binary="$binary/$executable"
    fi
    [[ -f "$binary" ]] || fail "$name framework binary not found: $binary"
    kind="$(file -Lb "$binary")"
    [[ "$kind" == *"dynamically linked shared library"* ]] || fail "$name must be a dynamic framework/library for the current dlopen bridge; got: $kind"
    otool -hv "$binary" | grep -q 'DYLIB' || fail "$name binary is not MH_DYLIB: $binary"

    actual_architectures="$(lipo -archs "$binary" 2>/dev/null)" || fail "$name binary is not a valid Mach-O universal/single-architecture file: $binary"
    for arch in $declared_architectures; do
      case " $actual_architectures " in
        *" $arch "*) ;;
        *) fail "$name slice $identifier declares architecture $arch but binary contains: $actual_architectures" ;;
      esac
    done
  done < <(python3 - "$plist" <<'PY'
import plistlib, sys
with open(sys.argv[1], "rb") as stream:
    info = plistlib.load(stream)
for item in info.get("AvailableLibraries", []):
    if item.get("SupportedPlatform") == "ios":
        print(item["LibraryIdentifier"] + "|" + item["LibraryPath"] + "|" + " ".join(item["SupportedArchitectures"]))
PY
)
}

mkdir -p "$FRAMEWORK_DIR" "$(dirname "$REPORT_PATH")"
report_entries=()
package_one() {
  local name="$1"
  local source="$2"
  [[ -n "$source" ]] || return 0
  validate_xcframework "$name" "$source"
  local destination="$FRAMEWORK_DIR/$(basename "$source")"
  rm -rf "$destination"
  ditto "$source" "$destination"
  report_entries+=("$name|$destination")
  echo "Packaged validated $name XCFramework: $destination"
}

package_one litert "$LITERT_XCFRAMEWORK"
package_one onnx "$ONNX_XCFRAMEWORK"

python3 - "$REPORT_PATH" "${report_entries[@]}" <<'PY'
import json, os, sys
path = sys.argv[1]
entries = sys.argv[2:]
frameworks = {}
for entry in entries:
    name, destination = entry.split("|", 1)
    frameworks[name] = {
        "path": os.path.relpath(destination, os.path.dirname(os.path.dirname(path))),
        "packaged": True,
        "dynamic": True,
        "deviceArm64": True,
        "simulatorArm64": True,
        "runtimeLinked": False,
        "runnable": False,
        "verified": False,
        "offline": False,
    }
payload = {
    "schemaVersion": 1,
    "platform": "ios",
    "deploymentTarget": "13.0",
    "frameworks": frameworks,
    "note": "Validated dynamic XCFramework slices are staged only. Runtime linkage and model execution are not asserted by packaging."
}
with open(path, "w", encoding="utf-8") as stream:
    json.dump(payload, stream, indent=2)
    stream.write("\n")
PY

echo "iOS framework staging complete. Runtime linkage remains unverified until native loader integration and device tests."
