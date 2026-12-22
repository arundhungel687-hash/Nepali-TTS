# Nepali G2P golden vectors for Android port

Status: reference fixture specification; no Kotlin G2P implementation is claimed yet.

## Pinned reference

- Frontend repository: https://github.com/Ampixa/nepa-newa-text-frontend
- Frontend commit: `b7395f282b74ee50ef24a93fa6a87778cf8f6226`
- Profile: `real_nepali_v0.2` (alias of the clear-standard profile)
- Reference test: `tests/test_real_nepali.py`
- Pipeline: number normalization -> lexicon lookup -> suffix stripping -> akshara parser -> diphthong contraction -> gemination -> anusvara context -> compound schwa -> final schwa -> clear-standard affricate rewrite.

## Golden phone sequences from upstream tests

The following expected outputs are copied from the pinned frontend's own tests. They are acceptance vectors for a future Kotlin port, not output from this Android app.

| Input | Expected clear-standard phones |
|---|---|
| चार | `ch aa r` |
| छ | `chh ax` |
| आज | `aa . j ax` |
| मान्छे | `m aa n . chh e` |
| सञ्चार | `s ax n . ch aa r` |
| चीन | `ch i n` |

Additional upstream assertions:

- The base Kathmandu profile returns `ts aa r` for चार and `aa . dz ax` for आज.
- The clear-standard profile changes the affricate labels to `ch/chh/j/jh`; it does not rewrite unrelated phones.
- For चीन, the result retains base phones `ts i n` for audit and reports the `clear_standard_affricates` decision.
- Text input `चार छ आज` is processed word-by-word as `ch aa r`, `chh ax`, and `aa . j ax`.
- The alias `real_nepali_v0.2` resolves to the clear-standard profile.

## Android acceptance requirements

1. Kotlin output must match every expected phone sequence byte-for-byte, including `.` syllable boundaries.
2. The Android test must include both base-profile and clear-standard-profile checks so that the affricate rewrite is isolated.
3. Add tests for conjuncts, nukta, final virama, chandrabindu, anusvara before homorganic stops, gemination, suffix stripping, punctuation, and compound schwa.
4. Do not test only the hand-written rule fallback. The upstream phonemizer is lexicon-first; a faithful port must either include a licensed lexicon with notices or clearly document and test a reduced-coverage mode.
5. Do not feed these phone strings to the model until the complete ordered token-to-ID mapping has been verified against the exact checkpoint export.

## Known non-goals / caveats

- These vectors do not establish that the profile is the only correct Nepali pronunciation. Dialect and listener validation remain necessary.
- These tests do not validate Matcha ONNX inference, speaker IDs, audio quality, or Android performance.
- The Android project currently has a separate Piper/eSpeak phonemizer path. This fixture does not change that path or TalkBack behavior.
