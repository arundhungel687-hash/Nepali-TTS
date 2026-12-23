#!/usr/bin/env python3
"""CPU smoke-test the pinned Kala Piper-plus ONNX with its exact Nepali frontend.

This is an isolated compatibility test. It does not modify or install anything
in the Android app. The model input IDs follow the training preprocessing:
BOS + phone IDs (drop '.' and '|') + EOS.
"""
from __future__ import annotations

import argparse
import json
import math
import sys
import wave
from pathlib import Path

import numpy as np
import onnxruntime as ort


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--model", type=Path, required=True)
    parser.add_argument("--config", type=Path, required=True)
    parser.add_argument("--frontend", type=Path, required=True)
    parser.add_argument("--output-dir", type=Path, required=True)
    args = parser.parse_args()

    sys.path.insert(0, str(args.frontend.resolve()))
    from real_nepali.g2p import phonemize_text

    config = json.loads(args.config.read_text(encoding="utf-8"))
    id_map = config["phoneme_id_map"]
    speaker_map = config["speaker_id_map"]
    inference = config["inference"]
    sample_rate = int(config["audio"]["sample_rate"])

    session = ort.InferenceSession(
        str(args.model),
        providers=["CPUExecutionProvider"],
    )
    inputs = {item.name: item for item in session.get_inputs()}
    outputs = {item.name: item for item in session.get_outputs()}
    expected_inputs = {"input", "input_lengths", "scales", "sid"}
    if set(inputs) != expected_inputs:
        raise RuntimeError(
            f"Unexpected ONNX inputs: {sorted(inputs)}; expected {sorted(expected_inputs)}"
        )
    if "output" not in outputs:
        raise RuntimeError(f"Missing waveform output; found {sorted(outputs)}")

    sentences = [
        "नेपाल सुन्दर देश हो।",
        "नमस्कार, तपाईंलाई कस्तो छ?",
    ]
    speakers = ["kala", "barsha"]
    args.output_dir.mkdir(parents=True, exist_ok=True)

    for speaker in speakers:
        if speaker not in speaker_map:
            raise RuntimeError(f"Speaker {speaker!r} is missing from config")
        sid = int(speaker_map[speaker])
        if sid < 0 or sid >= int(config["num_speakers"]):
            raise RuntimeError(f"Speaker ID {sid} is outside model range")

        for sentence_index, sentence in enumerate(sentences, start=1):
            words = phonemize_text(sentence, profile="real_nepali_v0.2")
            phones = [
                phone
                for word in words
                for phone in word.phones
                if phone not in {".", "|"}
            ]
            if not phones:
                raise RuntimeError(f"Frontend produced no phones for {sentence!r}")

            ids = [int(id_map["^"][0])]
            missing = [phone for phone in phones if phone not in id_map]
            if missing:
                raise RuntimeError(
                    f"Frontend emitted phones absent from checkpoint map: {sorted(set(missing))}"
                )
            ids.extend(int(id_map[phone][0]) for phone in phones)
            ids.append(int(id_map["$"][0]))
            if max(ids) >= int(config["num_symbols"]):
                raise RuntimeError("Phone ID exceeds checkpoint num_symbols")

            feed = {
                "input": np.asarray([ids], dtype=np.int64),
                "input_lengths": np.asarray([len(ids)], dtype=np.int64),
                "scales": np.asarray(
                    [
                        inference["noise_scale"],
                        inference["length_scale"],
                        inference["noise_w"],
                    ],
                    dtype=np.float32,
                ),
                "sid": np.asarray([sid], dtype=np.int64),
            }
            waveform = session.run(["output"], feed)[0]
            samples = np.asarray(waveform).reshape(-1)
            if samples.size == 0 or not np.isfinite(samples).all():
                raise RuntimeError("ONNX produced empty or non-finite audio")
            peak = float(np.max(np.abs(samples)))
            rms = float(math.sqrt(float(np.mean(np.square(samples, dtype=np.float64)))))
            if peak <= 1e-7 or rms <= 1e-8:
                raise RuntimeError("ONNX output is silent or effectively zero")
            if samples.size / sample_rate > 60:
                raise RuntimeError("Unexpectedly long audio output")

            pcm = (np.clip(samples, -1.0, 1.0) * 32767.0).astype("<i2")
            output = args.output_dir / f"{speaker}-{sentence_index}.wav"
            with wave.open(str(output), "wb") as wav:
                wav.setnchannels(1)
                wav.setsampwidth(2)
                wav.setframerate(sample_rate)
                wav.writeframes(pcm.tobytes())

            print(
                f"PASS speaker={speaker} sid={sid} sentence={sentence_index} "
                f"phones={len(phones)} samples={samples.size} "
                f"duration={samples.size / sample_rate:.2f}s "
                f"peak={peak:.5f} rms={rms:.5f} file={output}"
            )

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
