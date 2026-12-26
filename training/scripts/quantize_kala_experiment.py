#!/usr/bin/env python3
"""Experimental dynamic-int8 quantization audit for the pinned Kala ONNX.

This is diagnostic only. It never replaces the FP32 model or changes the APK.
It compares waveform validity, numerical similarity, file size, and CPU timing
for fixed Nepali sentences and the two documented speaker IDs.
"""
from __future__ import annotations

import argparse
import json
import math
import sys
import time
import wave
from pathlib import Path

import numpy as np
import onnxruntime as ort
from onnxruntime.quantization import QuantType, quantize_dynamic


def make_feed(sentence: str, speaker: str, config: dict, frontend_module):
    words = frontend_module.phonemize_text(sentence, profile="real_nepali_v0.2")
    phones = [
        phone for word in words for phone in word.phones
        if phone not in {".", "|"}
    ]
    if not phones:
        raise RuntimeError(f"No phones generated for {sentence!r}")
    id_map = config["phoneme_id_map"]
    missing = sorted(set(phones) - set(id_map))
    if missing:
        raise RuntimeError(f"Missing checkpoint phone IDs: {missing}")
    ids = [int(id_map["^"][0])]
    ids.extend(int(id_map[phone][0]) for phone in phones)
    ids.append(int(id_map["$"][0]))
    if max(ids) >= int(config["num_symbols"]):
        raise RuntimeError("Phone ID exceeds checkpoint vocabulary")
    sid = int(config["speaker_id_map"][speaker])
    if not 0 <= sid < int(config["num_speakers"]):
        raise RuntimeError(f"Invalid speaker ID for {speaker}")
    inference = config["inference"]
    feed = {
        "input": np.asarray([ids], dtype=np.int64),
        "input_lengths": np.asarray([len(ids)], dtype=np.int64),
        "scales": np.asarray([
            inference["noise_scale"],
            inference["length_scale"],
            inference["noise_w"],
        ], dtype=np.float32),
        "sid": np.asarray([sid], dtype=np.int64),
    }
    return feed, len(phones), int(config["audio"]["sample_rate"])


def run_once(session, feed):
    started = time.perf_counter()
    output = session.run(["output"], feed)[0]
    elapsed = time.perf_counter() - started
    samples = np.asarray(output, dtype=np.float32).reshape(-1)
    if samples.size == 0 or not np.isfinite(samples).all():
        raise RuntimeError("Model returned empty or non-finite audio")
    peak = float(np.max(np.abs(samples)))
    rms = float(np.sqrt(np.mean(np.square(samples, dtype=np.float64))))
    if peak <= 1e-7 or rms <= 1e-8:
        raise RuntimeError("Model returned silent audio")
    return samples, elapsed, peak, rms


def write_wav(path: Path, samples: np.ndarray, sample_rate: int):
    pcm = (np.clip(samples, -1.0, 1.0) * 32767.0).astype("<i2")
    with wave.open(str(path), "wb") as wav:
        wav.setnchannels(1)
        wav.setsampwidth(2)
        wav.setframerate(sample_rate)
        wav.writeframes(pcm.tobytes())


def similarity(reference: np.ndarray, candidate: np.ndarray) -> dict:
    common = min(reference.size, candidate.size)
    if common == 0:
        raise RuntimeError("No overlapping waveform samples")
    a = reference[:common].astype(np.float64)
    b = candidate[:common].astype(np.float64)
    diff = a - b
    ref_rms = float(np.sqrt(np.mean(a * a)))
    diff_rms = float(np.sqrt(np.mean(diff * diff)))
    corr = 0.0
    if np.std(a) > 0 and np.std(b) > 0:
        corr = float(np.corrcoef(a, b)[0, 1])
    snr = 20.0 * math.log10(max(ref_rms, 1e-12) / max(diff_rms, 1e-12))
    return {
        "fp32_samples": int(reference.size),
        "int8_samples": int(candidate.size),
        "duration_delta_ms": (candidate.size - reference.size) / 22050.0 * 1000.0,
        "overlap_normalized_rmse": diff_rms / max(ref_rms, 1e-12),
        "overlap_snr_db": snr,
        "overlap_correlation": corr,
    }


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--model", type=Path, required=True)
    parser.add_argument("--config", type=Path, required=True)
    parser.add_argument("--frontend", type=Path, required=True)
    parser.add_argument("--output-dir", type=Path, required=True)
    args = parser.parse_args()

    sys.path.insert(0, str(args.frontend.resolve()))
    from real_nepali import g2p

    config = json.loads(args.config.read_text(encoding="utf-8"))
    args.output_dir.mkdir(parents=True, exist_ok=True)
    quantized_path = args.output_dir / "kala-dynamic-int8.onnx"

    print("Creating experimental dynamic-int8 ONNX; FP32 source remains untouched.")
    quantize_dynamic(
        model_input=str(args.model),
        model_output=str(quantized_path),
        weight_type=QuantType.QInt8,
        op_types_to_quantize=["MatMul", "Gemm"],
        per_channel=True,
    )

    fp_session = ort.InferenceSession(str(args.model), providers=["CPUExecutionProvider"])
    q_session = ort.InferenceSession(str(quantized_path), providers=["CPUExecutionProvider"])
    cases = [
        ("नेपाल सुन्दर देश हो।", "kala"),
        ("नमस्कार, तपाईंलाई कस्तो छ?", "kala"),
        ("नेपाल सुन्दर देश हो।", "barsha"),
        ("नमस्कार, तपाईंलाई कस्तो छ?", "barsha"),
    ]
    results = []
    sample_rate = int(config["audio"]["sample_rate"])

    for index, (sentence, speaker) in enumerate(cases, start=1):
        feed, phone_count, sr = make_feed(sentence, speaker, config, g2p)
        fp_samples, fp_seconds, fp_peak, fp_rms = run_once(fp_session, feed)
        q_samples, q_seconds, q_peak, q_rms = run_once(q_session, feed)
        stem = f"{index}-{speaker}"
        write_wav(args.output_dir / f"{stem}-fp32.wav", fp_samples, sr)
        write_wav(args.output_dir / f"{stem}-dynamic-int8.wav", q_samples, sr)
        results.append({
            "sentence": sentence,
            "speaker": speaker,
            "phone_count": phone_count,
            "fp32_seconds": fp_seconds,
            "int8_seconds": q_seconds,
            "fp32_peak": fp_peak,
            "int8_peak": q_peak,
            "fp32_rms": fp_rms,
            "int8_rms": q_rms,
            "similarity": similarity(fp_samples, q_samples),
        })
        print(
            f"speaker={speaker} case={index} fp32={fp_seconds:.3f}s "
            f"int8={q_seconds:.3f}s "
            f"NRMSE={results[-1]['similarity']['overlap_normalized_rmse']:.6f} "
            f"SNR={results[-1]['similarity']['overlap_snr_db']:.2f}dB"
        )

    report = {
        "status": "diagnostic_only_not_a_release_gate",
        "quantization": {
            "method": "onnxruntime.quantization.quantize_dynamic",
            "weight_type": "QInt8",
            "operators_requested": ["MatMul", "Gemm"],
            "per_channel": True,
        },
        "model": {
            "fp32_bytes": args.model.stat().st_size,
            "dynamic_int8_bytes": quantized_path.stat().st_size,
            "size_reduction_percent": (
                100.0 * (1.0 - quantized_path.stat().st_size / args.model.stat().st_size)
            ),
        },
        "runtime": {
            "onnxruntime_version": ort.__version__,
            "providers": ["CPUExecutionProvider"],
            "sample_rate": sample_rate,
            "cases": results,
        },
        "warning": (
            "Waveform similarity and CPU timing do not prove perceptual quality, "
            "Android speed, or TalkBack compatibility. Human listening and ARM64 "
            "device measurements are still required."
        ),
    }
    (args.output_dir / "report.json").write_text(
        json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8"
    )
    print(json.dumps(report["model"], indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
