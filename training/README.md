# Building a better Nepali female + male TTS model

This directory documents the reproducible research and training path for a future Nepali multi-speaker model. It does not claim that a new model has already been trained.

## Objective

Train or fine-tune one Nepali TTS model with at least one verified female speaker and one verified male speaker. The target is standard, understandable Nepali with natural rhythm and a pleasant voice, while keeping a mobile deployment path open.

## Recommended staged approach

1. **Data audit first.** Start with legally usable Nepali speech and transcripts. Check the dataset license and speaker consent before downloading, training, or redistributing anything. Do not mix incompatible non-commercial datasets into a model intended for unrestricted public distribution.
2. **Speaker verification.** Maintain a speaker registry with explicit self-reported/consented speaker identity. Never infer gender from speaker IDs or filenames. Keep speakers separate in train, validation, and test splits as appropriate.
3. **Transcript cleanup.** Normalize spelling consistently, preserve punctuation, and manually review conjuncts, numbers, dates, currency, names, and code-switching. Keep original transcripts and normalized transcripts separately.
4. **Baseline comparison.** Synthesize the fixed 40-sentence benchmark using the current Google female and Chitwan male baselines. Keep the exact audio and settings.
5. **Model experiment.** First evaluate the compact Matcha-TTS Nepali candidate and its full inference pipeline (acoustic model, vocoder, G2P/phonemizer, and speaker conditioning). In parallel, evaluate the larger Nepal Get Online model as a quality reference, not as an assumed mobile deployment.
6. **Fine-tuning only after audit.** If a candidate is legally usable and its architecture supports it, fine-tune with balanced, clean, speaker-labelled recordings. Do not train on noisy, clipped, duplicated, or uncertain transcripts.
7. **Export and optimize.** Export the complete inference graph to ONNX or another mobile-supported format. Test dynamic shapes, phoneme/token mapping, speaker IDs, output sample rate, quantization, memory, and CPU latency. A single acoustic ONNX file is not sufficient if a separate vocoder or frontend is required.
8. **Android integration.** Package downloadable model files separately from the APK, verify SHA-256, safely extract files, and preserve the existing Google/Chitwan fallback. Keep TalkBack compatibility and cancellation tests.
9. **Human listening gate.** Compare candidates with the same benchmark at matched loudness. Require separate ratings for pronunciation, naturalness, clarity, pleasantness, fatigue, and reliability. Automated CER/WER is only a screening metric.

## Dataset structure

Use one directory per speaker and keep source recordings immutable:

```
dataset/
  metadata.csv
  audio/
    speaker_001/
      000001.wav
    speaker_002/
      000001.wav
```

Recommended metadata columns:

- `utterance_id`: unique stable identifier
- `speaker_id`: pseudonymous speaker identifier
- `speaker_gender_verified`: female / male / other / unknown, only where voluntarily provided and permitted
- `audio_path`: relative WAV path
- `transcript_original`: supplied transcript
- `transcript_normalized`: reviewed training transcript
- `duration_seconds`: measured duration
- `sample_rate_hz`: measured sample rate
- `split`: train / validation / test
- `consent_record_id`: reference to the consent record, never publish private contact details
- `license`: exact dataset or recording license
- `review_status`: pending / reviewed / rejected

## Recording guidance

- Obtain explicit informed consent for TTS training and model redistribution, including whether a synthetic voice may be generated and shared.
- Record in a quiet room with a consistent microphone distance and no background music.
- Use uncompressed mono WAV where possible; keep the original recording.
- Avoid clipping, echo, noise suppression artefacts, and inconsistent microphone gain.
- Record varied sentence lengths, punctuation, questions, respectful speech, numbers, dates, and common Nepali words.
- Do not ask a speaker to imitate another person's voice.
- Do not publish names, phone numbers, addresses, or other personal details in metadata.

## Mobile constraints

The app currently targets Android API 23+ and packages ARM64, ARMv7, and x86_64 native libraries. Any candidate must be tested against the actual runtime dependencies and memory limits. Do not assume a desktop PyTorch checkpoint can run in the Android app. Verify the complete frontend + acoustic model + vocoder pipeline and test on both low-memory ARMv7 and ARM64 phones.

## Release decision

A candidate may be promoted only after:
- source and redistribution licenses are documented;
- female and male identities are independently verified;
- the exact 40-sentence benchmark is generated without missing or corrupted audio;
- human listeners prefer it or rate it at least as well as the current baselines;
- APK download, checksum, extraction, reinstall, and offline operation pass;
- TalkBack can still speak, interrupt, and resume reliably;
- supported Android versions and ABIs are verified on real devices.

## Current status

- Current baselines: Google Nepali female and Chitwan male.
- Seto Bagh pack: not approved as a recommended voice based on user listening feedback.
- Matcha-TTS Nepali: research candidate; full mobile pipeline still needs validation.
- Nepal Get Online NGO Nepali TTS v1: quality-reference candidate; model size is a mobile constraint.
- No new model is approved or claimed to be trained yet.
