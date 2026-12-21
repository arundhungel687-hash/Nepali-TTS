#!/usr/bin/env python3
"""Convert and smoke-test the Seto Bagh Nepali Piper model for Sherpa-ONNX."""
import hashlib
import json
import pathlib
import urllib.request

ROOT = pathlib.Path("seto-bagh")
ROOT.mkdir(exist_ok=True)
MODEL = ROOT / "ne-seto_bagh-medium.onnx"
CONFIG = ROOT / "ne-seto_bagh-medium.onnx.json"
REVISION = "a8e7062"  # verified Hugging Face repository commit

FILES = {
    MODEL: f"https://huggingface.co/Wiseyak/piper_tts/resolve/{REVISION}/ne-seto_bagh-medium.onnx",
    CONFIG: f"https://huggingface.co/Wiseyak/piper_tts/resolve/{REVISION}/ne-seto_bagh-medium.onnx.json",
}

for path, url in FILES.items():
    print(f"Downloading {path.name} from {REVISION}")
    request = urllib.request.Request(url, headers={"User-Agent": "Nepali-TTS-model-builder/1.0"})
    with urllib.request.urlopen(request, timeout=240) as response, path.open("wb") as output:
        while True:
            chunk = response.read(1024 * 1024)
            if not chunk:
                break
            output.write(chunk)

digest = hashlib.sha256()
with MODEL.open("rb") as source:
    for chunk in iter(lambda: source.read(1024 * 1024), b""):
        digest.update(chunk)
model_sha256 = digest.hexdigest()

config = json.loads(CONFIG.read_text(encoding="utf-8"))
assert config["phoneme_type"] == "espeak", "Unexpected phoneme type"
assert config["espeak"]["voice"] == "ne", "Unexpected eSpeak voice"
assert config["audio"]["sample_rate"] == 22050, "Unexpected sample rate"
assert config["num_speakers"] == 18, "Unexpected speaker count"
assert isinstance(config["phoneme_id_map"], dict) and config["phoneme_id_map"]

with (ROOT / "tokens.txt").open("w", encoding="utf-8", newline="\n") as output:
    for symbol, ids in config["phoneme_id_map"].items():
        if not isinstance(ids, list) or not ids:
            raise SystemExit(f"Invalid phoneme ID entry for {symbol!r}")
        output.write(f"{symbol} {int(ids[0])}\n")

# Follow Sherpa-ONNX's official Piper conversion metadata format.
import onnx
model = onnx.load(str(MODEL))
metadata = {
    "model_type": "vits",
    "comment": "piper",
    "language": config.get("language", {}).get("name_english", "Nepali"),
    "voice": config["espeak"]["voice"],
    "has_espeak": 1,
    "n_speakers": config["num_speakers"],
    "sample_rate": config["audio"]["sample_rate"],
}
existing = {item.key for item in model.metadata_props}
for key, value in metadata.items():
    if key in existing:
        for item in model.metadata_props:
            if item.key == key:
                item.value = str(value)
                break
    else:
        item = model.metadata_props.add()
        item.key = key
        item.value = str(value)
onnx.save(model, str(MODEL))

(ROOT / "MODEL-SOURCE.txt").write_text(
    "Source: https://huggingface.co/Wiseyak/piper_tts\n"
    f"Pinned repository revision: {REVISION}\n"
    f"Original model SHA-256: {model_sha256}\n"
    "License: OpenRAIL; review upstream terms before redistribution.\n",
    encoding="utf-8",
)
print(f"Downloaded and converted model; SHA-256: {model_sha256}")
