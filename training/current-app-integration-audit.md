# Current Android App Integration Audit

Date: 2026-12-22  
Branch: `nepali-voice-quality-v2`

## Scope

This audit reads the current Android implementation before any new acoustic model is wired into the production TTS service. It is a source-level review, not a device-performance or audio-quality test.

## Current production path

- `NepaliTtsEngine.kt` creates Sherpa-ONNX `OfflineTts` instances from Piper VITS model folders.
- The app initializes Piper phonemization with the language key `ne`, normalizes input to Unicode NFC, then passes phoneme codepoints to Sherpa.
- `NepaliTtsService.kt` is the Android `TextToSpeechService` endpoint used by Android apps and TalkBack.
- The service streams PCM16 mono audio through `SynthesisCallback`, checks cancellation between callback buffers, and applies a bounded gain of 1.8.
- Installed voice discovery is guarded by the installer checksum marker and required model files.
- The currently supported production choices are Chitwan male and Google Nepali female. They must remain available as fallback until a replacement passes listening and device tests.

## Why Matcha cannot be dropped into the current loader

The Matcha candidate is an end-to-end ONNX graph with a different input contract from the current Sherpa Piper VITS loader. The current loader expects a Piper VITS model, Piper tokens and the Sherpa VITS configuration. The Matcha graph instead requires integer phoneme/token IDs, sequence lengths, scale values and a speaker input; its output is already waveform audio when the embedded-vocoder graph is used.

Therefore:
- Do not point `NepaliTtsEngine.get()` at the Matcha ONNX file.
- Do not pass raw Devanagari text to the graph.
- Do not assume the current Piper phonemizer produces the exact Matcha training token IDs.
- Do not assume Sherpa's standard Matcha interface accepts this single embedded-vocoder graph.

## Safe proof-of-concept sequence

1. Obtain the exact ONNX artifact and record its SHA-256, size, model-card revision and license.
2. Inspect ONNX graph metadata: input/output names, dtypes, ranks, dynamic dimensions, opset and embedded/external tensor data.
3. Recover the exact training-time text normalization, G2P mapping and token inventory used by this checkpoint.
4. Verify speaker IDs from the balanced fine-tune checkpoint itself; do not copy speaker IDs from a different checkpoint.
5. Build an isolated Android test harness using the official ONNX Runtime Android Java/Kotlin API. Keep it outside the production TTS service initially.
6. First run CPU inference with one short benchmark sentence; verify output is finite, non-empty PCM at the expected sample rate.
7. Measure cold-start time, synthesis latency, peak memory, APK/AAB size and thermal/battery behavior on a real ARM64 phone.
8. Compare female and male outputs using the same 40-sentence Nepali benchmark and human listening rubric.
9. Only after successful testing, integrate behind a feature flag and preserve the Chitwan/Google fallback.

Official mobile guidance recommends measuring model size, latency and power on the target device; CPU is the baseline, while XNNPACK/NNAPI behavior is model- and device-specific. Android's NNAPI API is deprecated from Android 15, so it must not be the only execution path.

## Accessibility and release gates

- Never make the experimental model the default Android/TalkBack engine before it passes a real TalkBack coexistence test.
- Test interruption, swipe navigation, screen-reader speech, app foreground/background transitions and service restart.
- Keep the existing fallback voice selectable if experimental model initialization fails.
- Do not publish a new APK as a voice-quality upgrade unless the model is actually included, the app build passes, and the audio has been listened to on target hardware.

## Current result

The app source is suitable for a separate Matcha/ONNX Runtime proof of concept, but the candidate is **not integrated**. No conclusion about its Nepali pronunciation or naturalness can be made until its exact frontend is reproduced and the generated audio is listened to.
