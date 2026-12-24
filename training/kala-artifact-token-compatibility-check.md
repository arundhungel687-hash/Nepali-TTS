# Kala VITS Artifact and Android Frontend Compatibility — Detailed Check

Date: 2026-12-23
Branch: `nepali-voice-quality-v2`
Model revision inspected: `90a66e818fbb4e19a8ba9b191da422a70e46a296`

## Verified artifact facts

The pinned Hugging Face revision exposes:
- `real_nepali_v02_kala.fp32.onnx`: 77.7 MB, SHA-256 `ab85d482a61d9d76dad79b492f5ef3985698b24735497fe9646cd7a0c4b75ffd`.
- `config.json`: 3.53 kB.
- `speaker_id_map.json`.
- The repository also includes a 935 MB training checkpoint, which is not needed for Android inference and must not be downloaded into the app.
- Model sample rate: 22,050 Hz.
- The ONNX model card lists inputs `input`, `input_lengths`, `scales`, and `sid`.
- Config reports `num_symbols=173`, `num_speakers=6`, `phoneme_type=text`, `phoneme_map={}`, and a `phoneme_id_map`.

## Critical frontend/token finding

This model is not compatible with the app's current raw Piper/eSpeak phonemizer path merely because both are called Nepali VITS:
- The model card says it was trained using Ampixa `real_nepali` G2P, not eSpeak.
- The config's phone map explicitly includes model-specific symbols such as `axn`, `aan`, `axj`, `axw`, `ew`, `ow`, `sx`, `ny`, `nx`, geminated consonants, and the clear-standard affricates `ch/chh/j/jh`.
- The current app's production `NepaliTtsEngine.phonemes()` still calls `piperPhonemizeText(text, "ne")`; it does not call the isolated Kotlin `NepaliG2pFrontend`.
- The current Kotlin parser/profile does not yet demonstrate complete coverage of every model symbol or exact token-ID equivalence. Its tests prove selected parser cases, not full frontend parity.
- The existing app's `OfflineTtsVitsModelConfig` loader requires a Sherpa `tokens.txt` file beside the ONNX. The Kala model repository advertises a Piper `config.json` with `phoneme_id_map`; do not assume that file is interchangeable with Sherpa's `tokens.txt`. A deterministic, tested conversion may be required, or Sherpa's Piper-specific model path must be verified.

## Speaker metadata resolution

The model config has six speaker slots:
- algenib=0
- barsha=1
- kala=2
- slr143_F=3
- slr43_0546=4
- slr43_2099=5

The public speaker table exposes five voices (IDs 1–5); algenib is explicitly described as synthetic training data excluded from the public v0.2 release. Therefore ID 0 must not be exposed as a selectable voice. The public card recommends kala (ID 2) and barsha (ID 1), but does not provide trustworthy male/female labels for these human speakers. Do not label by gender without evidence.

## Current app compatibility blockers

1. Production synthesis always uses eSpeak/Piper phonemization and cannot feed Kala's expected G2P symbols.
2. The Kotlin G2P is an isolated candidate, not yet full parity; inventory and ID mapping coverage are not certified.
3. The app's current VITS loader expects Sherpa `tokens.txt`; the model repository supplies Piper `config.json`, so the artifact packaging path needs proof.
4. The app's current `NepaliTtsService` only advertises Chitwan and Google voices; no Kala speaker names are exposed.
5. The current installer accepts fixed tar.bz2 archives and requires a model-specific archive SHA-256, exact byte count, ONNX, tokens, and metadata. A new Kala package must be built and checksum-pinned; do not add an unverified URL.
6. License: model repository declares CC-BY-SA-4.0. Review attribution/share-alike obligations and include third-party G2P/lexicon notices before redistribution.

## Next safe implementation sequence

1. Fetch only the small pinned `config.json` and `speaker_id_map.json`; record their hashes and verify all phone IDs, including sparse/blank insertion behavior.
2. Inspect the model graph with ONNX tooling in a disposable CI job (do not add the 935 MB checkpoint). Record exact input/output tensor names, dtypes, ranks, opset, sample-rate metadata and whether Sherpa loads it directly.
3. Determine the correct Sherpa Piper token-file conversion from the pinned config and validate it against reference Piper inference.
4. Build an isolated host-side smoke test using the exact upstream G2P + model and compare phones/token IDs for the app's Nepali benchmark.
5. Port the exact required G2P/tokenizer to Kotlin; add an exhaustive test that every emitted symbol maps to exactly one valid model ID and that special tokens/blank insertion match upstream.
6. Only then build a separate Android test loader. Keep it opt-in and preserve current voices as fallbacks.
7. Measure CPU inference, cold-start, memory, thermal load, battery and actual audio on Galaxy A23.
8. Run TalkBack coexistence, cancellation, swipe navigation and service restart tests before exposing any new system voice.

## Decision

The pinned model is a real Piper-family VITS candidate and is worth testing in an isolated harness. It is **not yet a drop-in replacement** for the current production app. No model has been installed, run or listened to on an Android device in this work. No APK quality upgrade is approved.


## Sherpa conversion route confirmed (2026-12-23)

The official Sherpa-ONNX Piper conversion guide documents a direct conversion from a Piper `config.json`:
- Write each entry from `phoneme_id_map` to `tokens.txt` as `symbol id`.
- Add ONNX metadata including `model_type=vits`, `comment=piper`, language, voice, `has_espeak=1`, `n_speakers`, and `sample_rate`.
- Sherpa's VITS API supports pre-phonemized input through token strings, so the Android app can in principle supply custom G2P symbols through `GenerationConfig.tokens` rather than passing eSpeak phoneme codepoints.

This removes one uncertainty: a Piper-family config can be transformed into the file layout expected by Sherpa, using the documented conversion pattern. It does **not** prove this particular Kala ONNX graph will load in Sherpa v2.0.4. The graph still needs metadata injection, graph inspection, a real Sherpa CPU smoke test, and exact G2P/token parity.

Important implementation detail: the current `NepaliTtsService` already has a token-string generation branch for the old Seto Bagh experiment, but the current model resolver and voice discovery expose only Chitwan and Google. Reuse of that branch for Kala would require a separate model/speaker selection path and must not alter the current voices.

Official reference:
- https://k2-fsa.github.io/sherpa/onnx/tts/piper.html
- https://k2-fsa.github.io/sherpa/onnx/c-api/html/tts.html

## Updated decision

Kala now has a plausible Sherpa packaging route: generate `tokens.txt` from its pinned `phoneme_id_map`, attach the required Piper metadata, and feed exact G2P token strings to Sherpa. This is a **candidate route only**; no model conversion, graph load, Android inference, or audio listening has yet been performed.

## Deterministic Piper token-map converter added (2026-12-23)

Added `training/scripts/generate_piper_tokens.py` and unit tests under
`training/tests/`. The converter follows Sherpa's documented Piper layout:
each `phoneme_id_map` entry becomes `symbol id` in `tokens.txt`. It sorts
by numeric ID without renumbering, and fails closed on missing/invalid
`num_symbols`, non-singleton ID arrays, duplicate IDs, whitespace-bearing
symbols, and IDs outside the declared symbol range.

The GitHub Actions workflow now runs these Python tests before the Android
unit tests and APK build. This validates the conversion logic against fixtures;
it does **not** yet validate the real pinned Kala config, ONNX graph metadata,
Sherpa model loading, or audio output. The model binary remains outside Git
and no new voice is exposed in the app.


## Pinned config inspection and ONNX input caution (2026-12-23)

The pinned Hugging Face `config.json` page exposes a 106-entry `phoneme_id_map`
with IDs 0–105 and `num_symbols=173`. The CI workflow now downloads that exact
revision and checks the real file (not just fixtures) before converting it.
The converter preserves original IDs and does not renumber the map.

A separate important compatibility caution was found in Ampixa's training
guide: its custom ONNX exporter says multi-speaker/prosody models can expose
`input, input_lengths, scales, sid[, prosody_features]`; the model card's
short input summary lists only `input, input_lengths, scales, sid`. The
training guide also records a base `prosody_dim=16`. Until the actual ONNX
graph is inspected, we must treat the optional `prosody_features` input as
unresolved. Standard Sherpa Piper metadata and a generated `tokens.txt` do
not by themselves prove the graph can load in Sherpa-ONNX v2.0.4.

Next gate: inspect the actual graph's input/output names, tensor types/shapes,
opset and metadata, then attempt a CPU smoke test against the exact Sherpa
version used by the app. The large ONNX binary has not been added to Git or
run in this environment; no Android voice or APK claim is made.



## Kotlin frontend parity review (2026-12-23)

A direct source-level comparison was made against the pinned upstream frontend commit
`b7395f282b74ee50ef24a93fa6a87778cf8f6226`, including its
`real_nepali/g2p.py`, `nepali_frontend/g2p/phonemizer.py`, and upstream
`tests/test_real_nepali.py`.

This review confirms that the current Kotlin frontend is **not yet parity-safe**:

- Upstream first consults its 48,585-entry candidate lexicon, then performs a
  longest-first lexicon-backed suffix strip, and only then uses rule G2P.
  The Kotlin candidate currently accepts a lexicon map from its caller, but
  the app has no approved, packaged equivalent lexicon. Testing it with an
  empty map therefore changes real word pronunciations.
- Upstream word-level lexicon entries may contain syllable-boundary markers
  such as `.`; the current Kotlin rule fallback flattens akshara phones and
  does not insert the same complete boundary stream.
- The upstream golden cases explicitly include `चार`, `छ`, `आज`,
  `मान्छे`, and `सञ्चार`. The current parser's base-map tests are not
  equivalent to final G2P tests and must not be described as such.
- The clear-standard rewrite is only the final label rewrite
  (`ts/tsh/dz/dzh` → `ch/chh/j/jh`); it cannot compensate for missing
  lexicon choices, normalization, suffix handling, or boundary differences.

Consequently, the Kotlin G2P must remain disabled for production Kala synthesis.
The next implementation gate is to establish a legally redistributable
lexicon strategy (including required Google/Ampixa attribution and model
CC-BY-SA-4.0 compatibility), then generate reference phone/token goldens from
the pinned Python frontend and compare the complete Kotlin output. No guessed
or rule-only replacement lexicon will be shipped.


## Android ONNX Runtime proof-of-concept result (2026-12-24)

GitHub Actions run #291 (commit `1e62ef11600004b2bbcd7c3c3dc68feeb495d79e`) completed successfully:
- The pinned 77.7 MB Kala checkpoint loaded through ONNX Runtime on an Android API 35 x86_64 emulator.
- The instrumentation test executed one inference and passed its non-empty, finite, non-zero waveform assertions (1/1 tests passed).
- The existing app unit tests passed.
- The production APK assembled and passed static checks for the Android TTS service, ARM64 Sherpa/Piper native libraries, and service DEX.
- The APK artifact uploaded successfully.

This proves the direct ONNX Runtime proof-of-concept can execute the pinned graph on the CI Android emulator. It does **not** prove speech intelligibility, Nepali pronunciation quality, speaker gender, Sherpa compatibility, Galaxy A23 performance, TalkBack coexistence, or production integration. The APK from this run still contains the existing production voice path; Kala remains isolated in `:kala-poc`.

### Next gate

1. Generate reference phone sequences from the exact pinned upstream Python frontend for a benchmark set, including `चार`, `छ`, `आज`, `मान्छे`, `चीन`, `सञ्चार`, `वर्ष`, `विकास`, `विश्वास`, `विश्वविद्यालय`, `नेपाल`, and mixed numbers/punctuation.
2. Resolve a legally redistributable lexicon strategy and include all required attribution/share-alike notices before packaging any frontend or lexicon data.
3. Compare the Kotlin frontend's complete phone sequence and token IDs against those reference goldens. Keep production routing unchanged until parity passes.
4. Separately test the model on a physical ARM64 Android device and validate audio quality and TalkBack coexistence before enabling a new system voice.
