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


## Kala v0.2 checkpoint compatibility update (2026-12-23)

The pinned ONNX graph audit now succeeds. The exact artifact has:

- ONNX IR 8, opset 15.
- Inputs: `input: INT64[batch_size, phonemes]`, `input_lengths: INT64[batch_size]`, `scales: FLOAT[3]`, `sid: INT64[batch_size]`.
- Outputs: `output: FLOAT[batch_size, 1, time]` and `durations: FLOAT[batch_size, phonemes]`.
- 355 initializers and no external tensor initializers.
- The graph file SHA-256 and byte size are pinned in the audit workflow.

The input signature resembles Piper VITS, and Sherpa v2.0.4's Piper VITS runner constructs those four inputs in the expected order and consumes the first output. **That signature match alone does not establish text-token compatibility.**

### Newly confirmed Sherpa tokenization blocker

The checkpoint's published `phoneme_id_map` contains multi-character phone symbols such as `aa`, `chh`, `txh:` and `ng:`. The pinned Ampixa frontend emits these as individual phone tokens; its training preprocessing converts those token strings directly to the configured integer IDs, while dropping the frontend's `.` syllable marker and `|` word separator and bracketing sequences with BOS/EOS.

Sherpa ONNX v2.0.4's VITS implementation does not accept those multi-character strings through `GenerationConfig.tokens`: it converts each supplied token string to UTF-32 and ignores it unless it contains exactly one Unicode codepoint. Its `phoneme_codepoints` route is also codepoint-based. Consequently, a standard Sherpa `tokens.txt` plus the existing `GenerationConfig.tokens` adapter cannot faithfully represent this checkpoint's multi-character phone vocabulary. Do not route Kala through the existing Piper/eSpeak phonemizer or the Seto Bagh token path.

### Integration decision

- Keep Chitwan and Google as the production fallback voices.
- Do not advertise Kala as installable through the Sherpa VITS loader.
- Build an isolated ONNX Runtime Android proof of concept that converts the pinned frontend's phone strings to the exact IDs in the checkpoint's `phoneme_id_map`, adds the training-time BOS/EOS sequence exactly once, and feeds the four ONNX inputs directly.
- Verify the token sequence against the pinned Python frontend and model config before inference.
- Run CPU inference on a host first, then on an ARM64 Android device; measure memory, latency, audio duration and output finiteness.
- Preserve the existing Android TTS service and IBM/TalkBack behavior until a separate accessibility test passes.

The official ONNX Runtime mobile guidance supports Android Java/C++ packages and recommends beginning with CPU inference before testing device-specific accelerators. The full Android package may materially increase app size, so package size and runtime memory are explicit proof-of-concept gates.

This is a source-level compatibility finding, not an audio-quality judgment. Kala pronunciation and naturalness remain unverified until real samples are listened to.
