#!/usr/bin/env bash
set -euo pipefail
SCRIPT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)/scripts/package-mobile-ios-frameworks.sh"
if [[ ! -f "$SCRIPT" ]]; then
  echo "Missing iOS framework packaging script" >&2
  exit 1
fi
grep -q 'AQLI_EDGE_IOS_LITERT_XCFRAMEWORK' "$SCRIPT"
grep -q 'AQLI_EDGE_IOS_ONNX_XCFRAMEWORK' "$SCRIPT"
grep -q 'simulatorArm64' "$SCRIPT"
grep -q 'runtimeLinked.*False' "$SCRIPT"
grep -q 'offline.*False' "$SCRIPT"
grep -q 'dynamically linked shared library' "$SCRIPT"
echo "iOS framework packaging contract checks passed"
