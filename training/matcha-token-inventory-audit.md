# Matcha Nepali token inventory audit

Status: source-order audit completed; runtime ONNX inference is still unverified.

## Pinned model source

- Repository: https://github.com/ansipd/matcha-tts-nepali
- Branch: `nepali`
- Commit pinned for this audit: `3b7b153cb0cf0afcf86acf5f6f0e8b94b7c82aa3`
- Nepali-only vocabulary: `matcha/text/nepali_symbols.py`
- Union vocabulary: `matcha/text/symbols.py`
- Model card: https://huggingface.co/sandipghimire/matcha-tts-nepali
- Model card reports `n_vocab=264`.

## Verified construction order

The upstream union vocabulary is constructed in this order:

1. PAD symbol `_`
2. Exact punctuation string
3. Uppercase and lowercase English letters
4. Exact IPA symbol string
5. Nepali phone list, appended only when a symbol is not already present

The Android `MatchaNepaliTokenIds` implementation follows this order and uses the same phone inventory. This matters because the model uses symbol IDs, not merely a set of equivalent labels.

## Key ID regression checks

The Android test pins these representative IDs from the upstream order:

| Symbol | ID |
|---|---:|
| `_` | 0 |
| space | 16 |
| `i` | 51 |
| `j` | 52 |
| `ts` | 208 |
| `tsh` | 209 |
| `dz` | 210 |
| `dzh` | 211 |
| `ch` | 256 |
| `chh` | 257 |
| `jh` | 258 |
| `ch:` | 259 |
| `chh:` | 260 |
| `j:` | 261 |
| `jh:` | 262 |
| `|` | 263 |

The period `.` is already present in the punctuation inventory at ID 4; it is not appended again.

## Scope and remaining checks

- The inventory has 264 entries, matching the model card's `n_vocab=264`.
- This audit verifies symbol construction and representative IDs; it does not yet prove that every runtime input token sequence matches the model's original training pipeline.
- The frontend must still produce the exact pinned `real_nepali_v0.2` phone stream, including number normalization, lexicon priority, suffix handling, schwa, anusvara, gemination, and syllable boundaries.
- Blank insertion and ONNX tensor shape/dtype must be checked against the exact exported ONNX graph before inference.
- No ONNX model is loaded by this code yet. No new voice is enabled in the app by this audit.
