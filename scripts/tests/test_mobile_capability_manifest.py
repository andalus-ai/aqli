import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path


GENERATOR = Path(__file__).resolve().parents[1] / "generate-mobile-capability-manifest.py"


class CapabilityManifestGeneratorTest(unittest.TestCase):
    def generate(self, **options):
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory) / "manifest.json"
            command = [sys.executable, str(GENERATOR), "--output", str(output)]
            for key, value in options.items():
                command.extend(["--" + key.replace("_", "-"), str(value)])
            subprocess.run(command, check=True, capture_output=True, text=True)
            return json.loads(output.read_text(encoding="utf-8"))

    def test_mobile_format_policy_prioritizes_litert_and_onnx(self):
        manifest = self.generate(formats="litert,onnx,safetensors,gguf")
        policies = {item["id"]: item["policy"] for item in manifest["formats"]}
        self.assertEqual(policies["litert"], "execution-priority")
        self.assertEqual(policies["onnx"], "execution-priority")
        self.assertEqual(policies["safetensors"], "import-only")
        self.assertEqual(policies["gguf"], "deferred")

    def test_declared_speech_features_are_not_reported_runnable(self):
        manifest = self.generate(features="speech-to-text,text-to-speech,vision")
        operations = {item["id"]: item for item in manifest["operations"]}
        for operation_id in ("speech-to-text", "text-to-speech", "vision"):
            self.assertTrue(operations[operation_id]["declared"])
            self.assertFalse(operations[operation_id]["available"])
            self.assertFalse(operations[operation_id]["runnable"])
            self.assertFalse(operations[operation_id]["verified"])

    def test_text_generation_fails_closed_without_packaged_backend(self):
        manifest = self.generate(
            features="text",
            litert_linked="true",
            litert_packaged="false",
            text_generation_runnable="true",
            text_generation_backend="litert",
        )
        operation = manifest["operations"][0]
        self.assertFalse(operation["available"])
        self.assertFalse(operation["compatible"])
        self.assertFalse(operation["runnable"])

    def test_text_generation_can_be_declared_runnable_but_not_verified(self):
        manifest = self.generate(
            features="text",
            litert_linked="true",
            litert_packaged="true",
            text_generation_runnable="true",
            text_generation_backend="litert",
        )
        operation = manifest["operations"][0]
        self.assertTrue(operation["available"])
        self.assertTrue(operation["compatible"])
        self.assertTrue(operation["runnable"])
        self.assertFalse(operation["verified"])
        self.assertFalse(operation["offline"])

    def test_legacy_audio_and_whispering_flags_are_accepted(self):
        manifest = self.generate(features="audio,whispering,tts")
        operation_ids = {item["id"] for item in manifest["operations"]}
        self.assertIn("speech-to-text", operation_ids)
        self.assertIn("text-to-speech", operation_ids)


if __name__ == "__main__":
    unittest.main()
