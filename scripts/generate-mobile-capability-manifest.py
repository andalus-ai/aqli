#!/usr/bin/env python3
"""Generate a conservative, target-specific Aqli Edge capability manifest."""
from __future__ import annotations

import argparse
import json
import platform as host_platform
import sys
from pathlib import Path

FORMAT_POLICY = {
    "litert": ("execution-priority", [".tflite", ".litert"]),
    "onnx": ("execution-priority", [".onnx"]),
    "safetensors": ("import-only", [".safetensors"]),
    "gguf": ("deferred", [".gguf"]),
}
OPERATION_IDS = {
    "text": "text-generation",
    "text-generation": "text-generation",
    "audio": None,
    "whispering": "speech-to-text",
    "stt": "speech-to-text",
    "tts": "text-to-speech",
    "function-calling": "function-calling",
    "speech-to-text": "speech-to-text",
    "text-to-speech": "text-to-speech",
    "streaming-asr": "streaming-asr",
    "streaming-tts": "streaming-tts",
    "vad": "vad",
    "vision": "vision",
    "embeddings": "embeddings",
    "image-segmentation": "image-segmentation",
    "multimodal": "multimodal",
}
BACKEND_IDS = ("litert", "litert-lm", "onnx-runtime")


def csv_values(value: str) -> list[str]:
    return list(dict.fromkeys(item.strip().lower() for item in value.split(",") if item.strip()))


def boolean(value: str) -> bool:
    return value.lower() in {"1", "true", "yes", "on"}


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", required=True)
    parser.add_argument("--runtime-version", default="0.1.0")
    parser.add_argument("--runtime-origin", default="aqli-builder-native-c")
    parser.add_argument("--platform", choices=("android", "ios", "macos", "windows", "linux", "web", "host"), default="host")
    parser.add_argument("--abis", default="")
    parser.add_argument("--formats", default="litert,onnx")
    parser.add_argument("--features", default="")
    parser.add_argument("--litert-linked", default="false")
    parser.add_argument("--litert-packaged", default="false")
    parser.add_argument("--litert-verified", default="false")
    parser.add_argument("--litert-lm-linked", default="false")
    parser.add_argument("--litert-lm-packaged", default="false")
    parser.add_argument("--litert-lm-verified", default="false")
    parser.add_argument("--onnx-linked", default="false")
    parser.add_argument("--onnx-packaged", default="false")
    parser.add_argument("--onnx-verified", default="false")
    parser.add_argument("--text-generation-runnable", default="false")
    parser.add_argument("--text-generation-backend", default="")
    args = parser.parse_args()

    formats = csv_values(args.formats)
    features = csv_values(args.features)
    unknown_formats = sorted(set(formats) - set(FORMAT_POLICY))
    unknown_features = sorted(set(features) - set(OPERATION_IDS))
    if unknown_formats:
        parser.error("unsupported model format(s): " + ", ".join(unknown_formats))
    if unknown_features:
        parser.error("unsupported mobile feature(s): " + ", ".join(unknown_features))

    format_entries = [
        {"id": fmt, "policy": FORMAT_POLICY[fmt][0], "extensions": FORMAT_POLICY[fmt][1]}
        for fmt in formats
    ]
    backends = [
        {
            "id": "litert",
            "linked": boolean(args.litert_linked),
            "packaged": boolean(args.litert_packaged),
            "verified": boolean(args.litert_verified),
            "version": None,
            "accelerators": ["cpu"],
        },
        {
            "id": "litert-lm",
            "linked": boolean(args.litert_lm_linked),
            "packaged": boolean(args.litert_lm_packaged),
            "verified": boolean(args.litert_lm_verified),
            "version": None,
            "accelerators": ["cpu"],
        },
        {
            "id": "onnx-runtime",
            "linked": boolean(args.onnx_linked),
            "packaged": boolean(args.onnx_packaged),
            "verified": boolean(args.onnx_verified),
            "version": None,
            "accelerators": ["cpu"],
        },
    ]

    operations = []
    seen_operations = set()
    for feature, operation_id in OPERATION_IDS.items():
        if operation_id is None or (feature not in features and operation_id not in features):
            continue
        if operation_id in seen_operations:
            continue
        seen_operations.add(operation_id)
        backend = args.text_generation_backend if operation_id == "text-generation" else ""
        runnable = operation_id == "text-generation" and boolean(args.text_generation_runnable)
        operations.append({
            "id": operation_id,
            "declared": True,
            "available": runnable,
            "compatible": runnable,
            "runnable": runnable,
            "verified": False,
            "offline": False,
            "streaming": operation_id in {"streaming-asr", "streaming-tts"},
            "backend": backend or None,
            "modelIds": [],
            "reason": "Native operation/model compatibility verification is pending.",
        })

    manifest = {
        "schemaVersion": 1,
        "runtime": {
            "name": "aqli_edge",
            "version": args.runtime_version,
            "origin": args.runtime_origin,
        },
        "target": {
            "platform": args.platform,
            "abis": csv_values(args.abis) or ([host_platform.machine()] if args.platform == "host" else []),
            "minimumOsVersion": None,
        },
        "formats": format_entries,
        "backends": backends,
        "operations": operations,
        "artifacts": [],
    }

    # Fail closed: runnable must never imply an unlinked/unpackaged backend.
    backend_by_id = {backend["id"]: backend for backend in backends}
    for operation in operations:
        if operation["runnable"]:
            backend = backend_by_id.get(operation["backend"])
            if not backend or not backend["linked"] or not backend["packaged"]:
                operation["available"] = False
                operation["compatible"] = False
                operation["runnable"] = False
                operation["reason"] = "Requested backend is not both linked and packaged."

    output = Path(args.output)
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    return 0


if __name__ == "__main__":
    sys.exit(main())
