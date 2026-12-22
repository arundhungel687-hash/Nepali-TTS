# Matcha ONNX Android feasibility note

Reviewed: 2026-12-22
Project branch: `nepali-voice-quality-v2`

## Finding: a full-waveform ONNX export exists

Upstream model repository:
- https://huggingface.co/sandipghimire/matcha-tts-nepali
- ONNX file: `finetune_balanced/matcha_nepali_ft_best_e2e.onnx`
- Published file size: approximately 140 MB.
- The upstream repository labels the model as multi-speaker and lists female speaker 0 and male speaker 1 in its general model card. The balanced fine-tune has a separate evaluation JSON; do not assume speaker mapping without checking its exact samples and metadata.

The upstream ONNX exporter can embed the HiFi-GAN vocoder into the same graph. Its inference script checks whether the first output is named `wav`; if so, it writes waveforms directly. Therefore this particular `*_e2e.onnx` is intended to be an end-to-end waveform graph rather than a mel-only acoustic graph. This still does **not** mean raw Devanagari text can be passed directly to ONNX.

## Inputs and Android responsibilities

The upstream inference code constructs these graph inputs:
- `x`: padded integer phoneme/token IDs
- `x_lengths`: token sequence lengths
- `scales`: float pair [temperature, speaking_rate/length_scale]
- `spks`: speaker ID for the multi-speaker graph

Before inference, upstream Python calls `process_text(...)` from the Matcha CLI. That preprocessing uses the Nepali text frontend/tokenizer. The Android app must reproduce the exact same text normalization, G2P conversion, token inventory, padding, tensor types, speaker mapping, and output sample rate. Sending UTF-8/Devanagari character IDs directly would be incorrect.

The upstream exporter source shows the embedded vocoder path and waveform outputs; its inference source shows the expected inputs and Python text preprocessing:
- https://github.com/ansipd/matcha-tts-nepali/blob/nepali/matcha/onnx/export.py
- https://github.com/ansipd/matcha-tts-nepali/blob/nepali/matcha/onnx/infer.py

## Existing app integration gap

The current Android app dependency list includes Sherpa-ONNX and Piper phonemizer. It does not currently include Microsoft's ONNX Runtime Android Java package. Sherpa-ONNX documents Matcha support, but its documented Matcha interface expects an acoustic model plus a separate vocoder and token/lexicon resources. The exported Nepali end-to-end graph has a different graph contract, so do not assume it can be loaded by the existing Sherpa Matcha interface without a compatibility test.

Recommended proof of concept:
1. Obtain the upstream 140 MB ONNX file and pin its exact revision and SHA-256.
2. Inspect graph input/output names, tensor element types, dynamic dimensions, and opset.
3. Run a reference inference with upstream Python on the fixed Nepali benchmark and save reference WAV files.
4. Implement a small Android-only ONNX Runtime test harness with CPU execution first. Use the same upstream text frontend and compare token arrays exactly.
5. Test female and male speaker IDs independently, including sample duration, peak/RMS loudness, memory use, real-time factor, and repeated-run stability on ARM64.
6. Only after CPU works, test XNNPACK or NNAPI; do not assume hardware acceleration will improve performance on every device.
7. Integrate with the Android TTS service only after the proof of concept passes. Keep current Google/Chitwan fallback and TalkBack cancellation behavior.

## Model quality caution

The balanced fine-tune's published `eval_finetune.json` chooses epoch 8 and reports different CER values across speaker/temperature combinations. The file itself says lower is better and asks users to listen to samples. These automatic scores are not a substitute for human Nepali listening. Use the project's fixed 40-sentence listening benchmark and compare at matched loudness.

## License and redistribution

The upstream model card states:
- Rasa training data: CC-BY-4.0, with changes to be attributed.
- Model weights and samples: CC-BY-4.0.
- Matcha acoustic model code: MIT.
- Ampixa Nepali G2P frontend and associated resources: CC-BY-SA-4.0.

Any redistribution must include the required attribution and license notices. Because the frontend is share-alike, review whether the way it is bundled/redistributed with the app triggers obligations before shipping it. Do not remove upstream notices.

## Current decision

- **Promote to first Android proof-of-concept candidate**, not production voice.
- The 140 MB ONNX graph is downloadable separately from the APK and is small enough to investigate, but its memory/latency on the target phone is unknown.
- No model has yet been downloaded, executed on Android, or integrated into the APK.
- No claim is made that its synthesized voice is better than the user's current Google female / Chitwan male voices.
