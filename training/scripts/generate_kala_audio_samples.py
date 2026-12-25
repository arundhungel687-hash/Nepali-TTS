#!/usr/bin/env python3
"""Generate listenable WAV samples from the pinned Kala ONNX model and real Nepali G2P."""
from __future__ import annotations

import argparse
import json
import math
import sys
import wave
from pathlib import Path

import numpy as np
import onnxruntime as ort


def encode_tokens(word: str, frontend_root: Path, config: dict) -> tuple[list[str], list[int], str]:
    sys.path.insert(0, str(frontend_root.resolve()))
    from real_nepali.g2p import phonemize_word

    result = phonemize_word(word, profile="real_nepali_v0.2")
    id_map = config["phoneme_id_map"]
    num_symbols = int(config["num_symbols"])

    def one(token: str) -> int:
        ids = id_map.get(token)
        if not isinstance(ids, list) or len(ids) != 1:
            raise ValueError(f"Expected one Kala ID for {token!r}, got {ids!r}")
        value = ids[0]
        if not isinstance(value, int) or not 0 <= value < num_symbols:
            raise ValueError(f"Out-of-range Kala ID for {token!r}: {value!r}")
        return value

    token_ids = [one("^")]
    for phone in result.phones:
        if phone in {".", "|"}:
            continue
        if phone in {"^", "$"}:
            raise ValueError(f"Unexpected reserved G2P token: {phone!r}")
        token_ids.append(one(phone))
    token_ids.append(one("$"))
    if len(token_ids) < 3:
        raise ValueError("G2P produced no encodable phone tokens")
    return list(result.phones), token_ids, str(result.source)


def write_wav(path: Path, samples: np.ndarray, sample_rate: int) -> dict:
    samples = np.asarray(samples, dtype=np.float32).reshape(-1)
    if samples.size == 0 or not np.isfinite(samples).all():
        raise ValueError("Model returned empty or non-finite audio")
    peak = float(np.max(np.abs(samples)))
    rms = float(np.sqrt(np.mean(np.square(samples, dtype=np.float64))))
    if peak <= 1.0e-7:
        raise ValueError("Model returned a near-silent waveform")
    clipped = np.clip(samples, -1.0, 1.0)
    pcm16 = np.round(clipped * 32767.0).astype("<i2")
    path.parent.mkdir(parents=True, exist_ok=True)
    with wave.open(str(path), "wb") as output:
        output.setnchannels(1)
        output.setsampwidth(2)
        output.setframerate(sample_rate)
        output.writeframes(pcm16.tobytes())
    return {
        "file": path.name,
        "sample_rate_hz": sample_rate,
        "samples": int(samples.size),
        "duration_seconds": round(samples.size / sample_rate, 3),
        "peak_before_pcm_clip": peak,
        "rms_before_pcm_clip": rms,
        "clipped_sample_fraction": float(np.mean(np.abs(samples) > 1.0)),
    }


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--model", type=Path, required=True)
    parser.add_argument("--config", type=Path, required=True)
    parser.add_argument("--frontend-root", type=Path, required=True)
    parser.add_argument("--output-dir", type=Path, required=True)
    parser.add_argument("--word", default="चार")
    parser.add_argument("--speaker-ids", type=int, nargs="+", default=[1, 2])
    args = parser.parse_args()

    config = json.loads(args.config.read_text(encoding="utf-8"))
    phones, token_ids, source = encode_tokens(args.word, args.frontend_root, config)
    sample_rate = int(config.get("audio", {}).get("sample_rate", 22050))
    options = ort.SessionOptions()
    options.intra_op_num_threads = 2
    options.inter_op_num_threads = 1
    session = ort.InferenceSession(
        str(args.model), sess_options=options, providers=["CPUExecutionProvider"]
    )

    reports = []
    for speaker_id in args.speaker_ids:
        if not 0 <= speaker_id < int(config["num_speakers"]):
            raise ValueError(f"Invalid speaker ID: {speaker_id}")
        outputs = session.run(
            ["output"],
            {
                "input": np.asarray([token_ids], dtype=np.int64),
                "input_lengths": np.asarray([len(token_ids)], dtype=np.int64),
                "scales": np.asarray([0.667, 1.0, 0.8], dtype=np.float32),
                "sid": np.asarray([speaker_id], dtype=np.int64),
            },
        )
        path = args.output_dir / f"char-speaker-{speaker_id}.wav"
        audio_report = write_wav(path, outputs[0], sample_rate)
        reports.append({"speaker_id": speaker_id, **audio_report})

    report = {
        "text": args.word,
        "g2p_source": source,
        "phones": phones,
        "token_ids": token_ids,
        "speaker_ids": args.speaker_ids,
        "samples": reports,
        "note": "Speaker IDs are checkpoint IDs; no gender or subjective quality is inferred.",
    }
    args.output_dir.mkdir(parents=True, exist_ok=True)
    (args.output_dir / "audio-report.json").write_text(
        json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    print(json.dumps(report, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
