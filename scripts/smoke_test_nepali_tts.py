#!/usr/bin/env python3
"""Run real CPU inference for both official Nepali Piper models.

This validates the ONNX model + tokens + metadata + eSpeak phonemization path.
It does not replace Android-device or TalkBack testing.
"""
from pathlib import Path
import sys
import time

import sherpa_onnx
from piper_phonemize import phonemize_espeak

ROOT = Path(sys.argv[1])
TEXT = "नमस्कार। नेपाली भाषा हाम्रो पहिचान हो। आज मौसम राम्रो छ।"
MODELS = (
    ("chitwan", "ne_NP-chitwan-medium.onnx", 0),
    ("google-medium", "ne_NP-google-medium.onnx", 0),
)


def find_file(folder: Path, name: str) -> Path:
    matches = list(folder.rglob(name))
    if len(matches) != 1:
        raise RuntimeError(f"{folder}: expected exactly one {name}, found {len(matches)}")
    return matches[0]


for model_name, model_file, speaker_id in MODELS:
    model = find_file(ROOT / model_name, model_file)
    tokens = find_file(model.parent, "tokens.txt")
    config = sherpa_onnx.OfflineTtsConfig(
        model=sherpa_onnx.OfflineTtsModelConfig(
            vits=sherpa_onnx.OfflineTtsVitsModelConfig(
                model=str(model),
                tokens=str(tokens),
            ),
            num_threads=2,
            provider="cpu",
            debug=True,
        ),
    )
    tts = sherpa_onnx.OfflineTts(config)
    language = tts.lang
    if not language:
        raise RuntimeError(f"{model_name}: metadata did not provide an eSpeak language")
    sentences = phonemize_espeak(TEXT, language)
    phoneme_codepoints = [[ord(char) for char in sentence] for sentence in sentences if sentence]
    if not phoneme_codepoints:
        raise RuntimeError(f"{model_name}: phonemizer returned no Nepali phonemes")

    generation = sherpa_onnx.GenerationConfig()
    generation.sid = speaker_id
    generation.speed = 1.0
    generation.phoneme_codepoints = phoneme_codepoints

    started = time.monotonic()
    audio = tts.generate("", generation)
    elapsed = time.monotonic() - started
    sample_count = len(audio.samples)
    if sample_count <= 0 or audio.sample_rate <= 0:
        raise RuntimeError(f"{model_name}: inference returned empty/invalid audio")
    duration = sample_count / audio.sample_rate
    print(
        f"PASS {model_name}: lang={language}, sid={speaker_id}, "
        f"sample_rate={audio.sample_rate}, samples={sample_count}, "
        f"duration={duration:.2f}s, inference={elapsed:.2f}s"
    )
    del tts

print("PASS: both Nepali models completed real CPU speech generation.")
