# Nepali TTS data and model candidate audit

Last reviewed: 2026-12-22
Branch: `nepali-voice-quality-v2`

This is a research inventory, not a statement that any external dataset or checkpoint has been downloaded, trained on, or approved for release. Re-check the upstream license files and terms before every use.

## Decision summary

1. **First mobile experiment: Matcha-TTS Nepali (sandipghimire).** The model card describes a 22.05 kHz two-speaker model (female speaker ID 0, male speaker ID 1), approximately 20.9M acoustic-model parameters, a HiFi-GAN vocoder, and a Nepali G2P frontend. The repository lists CC-BY-4.0. This is a promising size/architecture candidate, but the complete inference pipeline must be inspected and exported/tested; the acoustic checkpoint alone is not a deployable Android voice.
2. **Quality reference: Nepal Get Online NGO Nepali TTS v1.** The model card describes a 0.6B Qwen3-TTS model with built-in female and male voices. It reports 1.69 GiB model weights plus a 650.7 MiB speech tokenizer (about 2.32 GiB total). Its card describes the model license as Apache-2.0 and source speech as CC-BY-4.0/CC0-1.0, with source filtering. This is too large to assume practical on-device use on the target phone; use it as a research/quality reference first. Verify the exact model revision, tokenizer terms, and all upstream dataset licenses before any redistribution.
3. **Do not combine all public datasets automatically.** Licenses differ and may impose non-commercial, attribution, or share-alike conditions.

## Dataset inventory

| Resource | What the upstream page says | Initial decision |
|---|---|---|
| [OpenSLR SLR143](https://www.openslr.org/143/) | Nepali male and female speech with matching TSV transcripts; 173 MB; listed as CC BY-NC-SA 4.0. | Useful research data, but non-commercial/share-alike terms make it unsuitable for an unrestricted commercial model. Do not mix into a permissively licensed release. |
| [OpenSLR SLR43](https://www.openslr.org/43) | High-quality multi-speaker Nepali female TTS data; 800 MB; CC BY-SA 4.0; speaker IDs are embedded in filenames. | Female-only source; share-alike obligations require legal review. It cannot supply the male speaker by itself. |
| [AI4Bharat Rasa](https://huggingface.co/datasets/ai4bharat/Rasa) | Used by the Matcha-TTS Nepali model card and NGO model card as a source for Nepali speech. | Inspect the exact dataset revision, per-record metadata, speaker permissions, and license before training. Do not assume the model card's license automatically grants rights to every upstream record. |
| [Common Voice Nepali](https://huggingface.co/datasets/fsicoli/common_voice_22_0) | NGO model card says it used a filtered Nepali subset under CC0-1.0. | Potentially useful after checking the exact release and consent/record metadata; preserve the exact revision and split manifest. |
| [NGO Nepali TTS v1](https://huggingface.co/nepalgetonline/ngo-nepali-tts-v1) | Two built-in studio voices; 0.6B model; approx. 2.32 GiB model plus tokenizer. | Quality reference only until device memory, latency, runtime, and offline deployment are proven. |

## Model candidate inventory

### Matcha-TTS Nepali
- Model card: https://huggingface.co/sandipghimire/matcha-tts-nepali
- Code/recipe referenced by card: https://github.com/ansipd/matcha-tts-nepali (branch `nepali`)
- Speaker mapping stated by card: female = 0, male = 1.
- Full pipeline to verify: text normalization, Nepali G2P/phonemizer, acoustic model, speaker conditioning, HiFi-GAN vocoder, sample-rate conversion.
- Required checks: license attribution, exact checkpoint hashes, reproducible synthesis, ONNX export of all required components, ARM64 and ARMv7 CPU latency, peak RAM, output quality, and offline operation.

### Imbatmann Matcha-TTS Nepali multispeaker v5.1
- Model card: https://huggingface.co/Imbatmann/matcha-tts-nepali-multispeaker-v5p1
- The card states CC-BY-4.0 and reports a 20.9M parameter two-speaker checkpoint with a vocoder and sample scripts.
- The Hugging Face page requires accepting access conditions before downloading. Do not automate around or bypass that gate.
- Its speaker descriptions and source recordings must be audited; speaker IDs alone do not prove gender or consent. Treat as a secondary research candidate, not an approved voice.

### Nepal Get Online NGO Nepali TTS v1
- Model card: https://huggingface.co/nepalgetonline/ngo-nepali-tts-v1
- The card describes a 0.6B model, two built-in voices, and approx. 2.32 GiB total model/tokenizer footprint.
- Do not assume it will fit or run efficiently on the target Android device. Benchmark memory and latency before considering mobile conversion.

## Legal and consent gates

Before using any recording:
- Record the exact source URL, dataset release/revision, license text, and file checksum.
- Verify that the license permits the intended training, derivative model creation, and distribution.
- Obtain explicit informed consent for any newly recorded speaker, including synthetic voice generation and model redistribution.
- Keep private consent records outside the public repository. Store only a pseudonymous consent reference in metadata.
- Do not clone a real person's voice without explicit permission.
- Keep incompatible licenses in separate experiments; never silently merge non-commercial/share-alike data into an unrestricted release.

## Required experiment sequence

1. Download only after license review; pin exact revisions and checksums.
2. Inspect metadata and speaker distribution; reject uncertain, duplicated, noisy, clipped, or transcript-mismatched clips.
3. Make speaker-disjoint train/validation/test splits where appropriate.
4. Generate the fixed 40-sentence benchmark with the same synthesis settings for every model.
5. Listen to all outputs and score pronunciation, naturalness, clarity, pleasantness, fatigue, loudness, and failure rate separately.
6. Export and benchmark the complete inference pipeline on real ARM64 and ARMv7 devices.
7. Keep the existing Google female and Chitwan male fallback until the new model passes the human-listening, Android, offline, and TalkBack gates.

## Current status

- No new model has been trained in this repository.
- No external model has been downloaded or integrated into the APK as part of this audit.
- Matcha-TTS Nepali is the first candidate for full-pipeline mobile feasibility testing.
- NGO Nepali TTS v1 is a quality reference, not a current APK candidate.
- SLR143 and SLR43 are not approved for a permissively distributed model without resolving their license obligations.
