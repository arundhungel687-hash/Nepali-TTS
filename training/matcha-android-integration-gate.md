# Matcha Nepali Android integration gate (source audit)

Status: source-level contract verified; **not yet an Android implementation and not yet an APK voice**.

## Exact upstream text path

The candidate model's upstream inference path is:

1. `matcha/onnx/infer.py` calls `process_text(0, line, "cpu")`.
2. `matcha/cli.py::process_text` calls `text_to_sequence(text, ["english_cleaners2"])`, then inserts blank ID 0 between every token with `intersperse(..., 0)`.
3. The Nepali training configuration selects `cleaners: [nepali_cleaners]`.
4. `matcha/text/cleaners.py::nepali_cleaners` calls Ampixa `real_nepali.g2p.phonemize_text(text, profile="real_nepali_v0.2")`, appends a `|` word-boundary token, and returns whitespace-separated phone tokens.
5. `matcha/text/__init__.py` maps each whitespace-separated token through the ordered `symbols` array in `matcha/text/symbols.py`.

The CLI's `english_cleaners2` is not the Nepali path. Android must reproduce the Nepali cleaner and exact tokenization, not transliterate Devanagari to Latin or feed raw text to ONNX.

## Model input/output contract

The upstream ONNX inference code supplies:
- `x`: int64 token IDs, with blank ID 0 inserted between every phone token;
- `x_lengths`: int64 sequence lengths after blank insertion;
- `scales`: float32 pair [temperature, speaking_rate/length_scale];
- `spks`: int64 speaker IDs when the ONNX graph has four inputs.

The embedded-vocoder export returns `wav` and `wav_lengths`. The model card identifies the main two-speaker model as female speaker 0 and male speaker 1. Do not transfer that mapping to a different fine-tuned checkpoint without verifying its metadata and reference samples.

## Vocabulary findings

The exact ordered symbol vocabulary is built by `matcha/text/symbols.py`, not by `matcha/text/nepali_symbols.py` alone. It includes:
- padding and punctuation/space;
- English letters and IPA symbols;
- Nepali base phones, geminates, clear-profile affricates, and word/syllable boundaries.

The Nepali phone inventory is also published in Ampixa `data/frontend/phones.tsv`, but that TSV is **not** the numeric model vocabulary. Numeric IDs depend on the complete ordered upstream `symbols` list. Android must pin the upstream commit and generate a checked-in ID fixture from that exact list. Never create IDs by sorting tokens or by using TSV row order.

## Required Android proof-of-concept gates

1. Pin exact upstream commits for the Matcha model code and Ampixa frontend; record model and frontend checksums.
2. Port or package the exact `real_nepali_v0.2` normalization/G2P behavior, including lexicon, suffix handling, schwa deletion, anusvara, gemination, punctuation and numbers. Preserve the upstream license notices and review CC-BY-SA-4.0 obligations before redistribution.
3. Generate golden cases from the upstream Python frontend and compare Android phone strings byte-for-byte.
4. Generate the complete ordered symbol-to-ID fixture from upstream `matcha/text/symbols.py`; test every token ID and blank insertion.
5. Inspect the actual ONNX graph: input/output names, dtypes, shapes, embedded vocoder, speaker input, and output sample rate. Model-card prose alone is insufficient.
6. Run a standalone ONNX Runtime Android CPU test on ARM64 before adding a runtime dependency to the production app. Measure cold-start time, real-time factor, peak memory and battery/thermal behavior on a Galaxy A23-class device.
7. Listen to a fixed Nepali benchmark with native speakers. Evaluate pronunciation, naturalness, clarity, pleasantness, fatigue and loudness for both speakers.
8. Only after all gates pass, add it as an optional voice while retaining the existing known-working voices and TalkBack-safe service behavior.

## Current decision

Proceed with a standalone proof of concept. Do **not** add the candidate to the production voice list, change the default engine, remove existing voices, or publish a new APK yet. The ONNX binary has not been downloaded and executed in this work session, and no Android inference result has been measured.


## Token inventory verification update (2026-12-22)

- The Android token adapter now has a unit test asserting that the complete ordered symbol inventory contains exactly 264 entries, matching the Nepali checkpoint card's declared `n_vocab=264`.
- The adapter still accepts only already-phonemized phone tokens. It is not a Devanagari G2P implementation and must not be wired directly to user text.
- The pinned Ampixa frontend's production path is lexicon-first, then suffix stripping, then rule-based akshara parsing and post-rules. Its lexicon is loaded from `data/frontend/candidates_lexicon.tsv`; the file's full content, provenance, license, and size must be audited before a faithful Android port can claim parity.
- The parser/post-rule implementation depends on source spans, conjunct structure, contextual anusvara, diphthong contraction, gemination, compound schwa deletion, and final-schwa policy. A character-by-character mapping would not be an acceptable substitute.
- Build #208 passed on 2026-12-22: unit tests, APK build, standalone-engine verification and artifact upload all completed successfully. This closes the current parser/token-helper build gate only; it does not validate the Matcha model or add a new voice.

## Candidate checkpoint review (2026-12-22)

The Hugging Face repository currently lists `finetune_balanced/matcha_nepali_ft_best_e2e.onnx` as a 140 MB Xet file and marks the ONNX artifact safe. The same folder contains a 251 MB training checkpoint flagged as unsafe because it contains pickle imports; the Android app must never load that training checkpoint.

Important limitations:

- The public model card documents the main model as female speaker 0 and male speaker 1, but this mapping must **not** be assumed for the separately fine-tuned balanced ONNX checkpoint until its graph and evaluation metadata are inspected.
- The public model card reports Whisper CER around 0.41 at roughly 20k steps and 0.4375 around 72k for its validation synthesis. This is a warning signal, not evidence of excellent Nepali pronunciation. It requires direct listening and independent native-speaker evaluation.
- The ONNX binary itself has not been downloaded in this environment: the model is hosted as a large Xet artifact and outbound binary retrieval is unavailable here. Therefore input/output names, tensor types/shapes, embedded-vocoder behavior, speaker input and sample rate remain unverified.
- No ONNX Runtime inference has been run on Android or on a Galaxy A23-class device. The 140 MB file size alone does not establish memory safety or acceptable latency.

Decision: keep this candidate out of the production voice list for now. Next gates are to obtain the exact ONNX artifact in a network-enabled build environment, inspect its graph, verify speaker IDs against samples, run CPU inference, and compare both speakers on the same Nepali benchmark. Do not ship a model download button or claim it is working before those gates pass.
