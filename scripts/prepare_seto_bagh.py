#!/usr/bin/env python3
"""Convert the pinned Seto Bagh Piper model to Sherpa-ONNX format."""
import hashlib
import json
import pathlib
import urllib.request

ROOT = pathlib.Path("seto-bagh")
ROOT.mkdir(exist_ok=True)
MODEL = ROOT / "ne-seto_bagh-medium.onnx"
CONFIG = ROOT / "ne-seto_bagh-medium.onnx.json"
EXPECTED_SHA256 = "af761920e169c27c07a497285cdc6ae4803024d06c5004e685e2c1280941358d"

FILES = {
    MODEL: "https://huggingface.co/Wiseyak/piper_tts/resolve/9375697/ne-seto_bagh-medium.onnx",
    CONFIG: "https://huggingface.co/Wiseyak/piper_tts/resolve/a8e7062/ne-seto_bagh-medium.onnx.json",
}

for path, url in FILES.items():
    print(f"Downloading {path.name}")
    request = urllib.request.Request(url, headers={"User-Agent": "Nepali-TTS-model-builder/1.0"})
    with urllib.request.urlopen(request, timeout=180) as response, path.open("wb") as output:
        while True:
            chunk = response.read(1024 * 1024)
            if not chunk:
                break
            output.write(chunk)

digest = hashlib.sha256()
with MODEL.open("rb") as source:
    for chunk in iter(lambda: source.read(1024 * 1024), b""):
        digest.update(chunk)
actual = digest.hexdigest()
if actual != EXPECTED_SHA256:
    raise SystemExit(f"Model SHA-256 mismatch: expected {EXPECTED_SHA256}, got {actual}")

config = json.loads(CONFIG.read_text(encoding="utf-8"))
assert config["phoneme_type"] == "espeak", "Unexpected phoneme type"
assert config["espeak"]["voice"] == "ne", "Unexpected eSpeak voice"
assert config["audio"]["sample_rate"] == 22050, "Unexpected sample rate"
assert config["num_speakers"] == 18, "Unexpected speaker count"
id_map = config["phoneme_id_map"]

with (ROOT / "tokens.txt").open("w", encoding="utf-8", newline="\n") as output:
    for symbol, ids in id_map.items():
        if not isinstance(ids, list) or not ids:
            raise SystemExit(f"Invalid phoneme ID entry for {symbol!r}")
        output.write(f"{symbol} {int(ids[0])}\n")

# Embed the exact metadata expected by Sherpa-ONNX's Piper VITS loader.
import onnx
model = onnx.load(str(MODEL))
del model.metadata_props[:]
metadata = {
    "model_type": "vits",
    "comment": "piper",
    "language": "Nepali",
    "voice": config["espeak"]["voice"],
    "has_espeak": 1,
    "n_speakers": config["num_speakers"],
    "sample_rate": config["audio"]["sample_rate"],
}
for key, value in metadata.items():
    item = model.metadata_props.add()
    item.key = key
    item.value = str(value)
onnx.save(model, str(MODEL))

(ROOT / "MODEL-SOURCE.txt").write_text(
    "Source: https://huggingface.co/Wiseyak/piper_tts\n"
    "ONNX revision: 9375697\n"
    "Config revision: a8e7062\n"
    f"Original ONNX SHA-256: {EXPECTED_SHA256}\n"
    "License: OpenRAIL; check the upstream license before redistribution.\n",
    encoding="utf-8",
)
print("Seto Bagh conversion completed.")
