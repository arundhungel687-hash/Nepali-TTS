# Nepali G2P Frontend Audit for Matcha Android POC

Date: 2026-12-22

## Finding

The Matcha Nepali model card identifies the training/inference frontend as Ampixa's `nepa-newa-text-frontend`, using the named `real_nepali` clear-standard profile. This is not interchangeable with the app's existing Piper/eSpeak phonemizer. Matcha's token IDs must be generated with the exact frontend revision and exact token inventory used by the exported checkpoint.

References:
- https://github.com/Ampixa/nepa-newa-text-frontend
- https://huggingface.co/sandipghimire/matcha-tts-nepali

## Critical dialect and pronunciation caveat

The frontend's README explicitly distinguishes its base Kathmandu Nepali phone policy from the optional `real_nepali` profile. The base policy emits `ts/tsh/dz/dzh` for च/छ/ज/झ; the clear-standard profile rewrites those labels to `ch/chh/j/jh`.

The frontend's own policy documentation says this rewrite is an experimental acoustic/product target, not a settled phonological correction. The README also says that the default profile reflects the documented standard and that listeners from different regions may prefer different realizations.

For this app, the clear-standard profile is the more sensible first listening candidate for broad, familiar Nepali pronunciation, but it must be compared with native listener judgments. Do not claim it is objectively the only correct pronunciation.

## What is portable and what is not

- The frontend's Python implementation is not directly executable inside the current Android Kotlin app.
- The main source code is MIT-licensed, but third-party lexicon and benchmark data under `data/external/` have their own upstream licenses and notices.
- The Matcha acoustic model weights are listed as CC-BY-4.0; the model card lists the G2P frontend/resources as CC-BY-SA-4.0. Redistribution needs attribution and share-alike review.
- The current app uses Piper phonemization (language key `ne`) and Sherpa Piper VITS. It does not yet implement Matcha's phone-to-token-ID mapping.
- A safe Android port must preserve the exact normalization, word splitting, phoneme sequence, special symbols, and token ID mapping used by the ONNX export. A generic Devanagari-to-IPA library is not sufficient.

## Required next engineering tasks

1. Pin the exact frontend Git commit used to prepare/export the selected ONNX checkpoint. If that revision cannot be established, the ONNX candidate is not yet reproducible.
2. Obtain the model's token inventory / token-to-ID mapping from the exact training/export artifacts.
3. Create golden test cases covering at least: चार, छ, आज, मान्छे, चीन, सञ्चार, वर्ष, विकास, विश्वास, विश्वविद्यालय, नेपाल, हाम्रो, numbers, punctuation and mixed English.
4. Run the Python reference frontend for those cases and store expected phone strings and token IDs.
5. Port only the required deterministic subset to Kotlin, with the exact pinned vocabulary and normalization rules.
6. Run the same golden tests in JVM unit tests before attempting ONNX inference.
7. Compare the clear-standard profile with the base profile using native Nepali listening; preserve a future dialect/style option if the judgments are mixed.

## Runtime dependency decision

The app's current `app/build.gradle.kts` has Sherpa-ONNX and Piper phonemizer dependencies, but no direct ONNX Runtime Android dependency. Do not add ONNX Runtime to the production app yet. First make an isolated proof-of-concept module that verifies the actual graph inputs/outputs and model compatibility; then measure CPU inference, memory and startup time on an ARM64 phone.

## Current status

This is a research/implementation plan only. The Matcha ONNX binary has not been downloaded or run in this environment, and no Matcha audio has been generated or heard. No new voice or APK is claimed.


## Lexicon size and redistribution audit (2026-12-22)

The pinned Ampixa frontend's `data/frontend/candidates_lexicon.tsv` is approximately 5.67 MB and contains 48,585 pronunciation rows (plus header). The source column identifies all 48,585 rows as `google_ne_lr_2018`. The upstream `data/external/google_ne_lr/NOTICE.md` states that the source lexicon is from Google's archived `google/language-resources` repository, pinned to commit `a90601024f07ab7e96c911243324e0adeb16da96`, and licensed CC BY 4.0 (Copyright 2018 Google Inc.). It requires attribution for redistribution and derivative work.

The frontend code repository itself is MIT, but its NOTICE explicitly separates third-party data licensing. Therefore the code's MIT license does not automatically cover the 48,585-entry lexicon. Before copying or packaging it in the Android app, include compliant attribution and verify how the model/voice distribution terms interact with the lexicon and Ampixa frontend's CC BY-SA-4.0 resources. If that review is unresolved, keep the lexicon out of the APK and do not claim full frontend parity.

The lexicon-first path is important: 48,585 entries can override the heuristic parser with attested pronunciations. A rule-only Kotlin port will not be equivalent. A production implementation needs either a licensed, packaged lexicon with attribution or a separately validated alternative lexicon, plus golden tests for both lexicon and rule fallbacks.

## Parser test correction (2026-12-22)

- Precomposed/decomposed nukta forms are distinguished: the tested input `फ़ज़` is two consonant-headed aksharas, each with an inherent vowel in the base-map stage, so its expected base phones are `f ax z ax`. Final schwa deletion is a later whole-word rule and is not part of `parseBasePhones`.
- The punctuation-scope test uses `चा।` and expects `ch aa`; danda is ignored by the base parser, while the matra supplies the vowel. This test does not claim full word-level phonemization.
- The first CI attempt after the parser change used the earlier test file revision and therefore reported the old expectations. A new CI run is required against the corrected test commit.
