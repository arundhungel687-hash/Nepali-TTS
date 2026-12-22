# Nepali TTS voice quality and device compatibility plan

## User acceptance requirement

This app is for blind and low-vision Nepali users. A voice is not ready for release merely because it generates audio or is exposed as an Android TTS voice. It must pass listening tests for clear standard Nepali pronunciation, natural prosody, pleasant timbre, intelligibility, and reliable TalkBack coexistence.

Do not label speakers female or male from speaker IDs alone. Verify every speaker with audio samples and listening review. Never advertise 18 speakers as 18 distinct gender-verified voices without evidence.

## Immediate voice policy

- Stop promoting the Seto Bagh 18-speaker pack as a recommended voice. User listening feedback reports that the tested voices sound poor and all sound male.
- Keep the already-tested Google Nepali Piper model as the current female-voice baseline and Chitwan as the current male-voice baseline. These are fallbacks, not claims of production-grade quality.
- Do not silently replace either baseline until a candidate has passed the same fixed Nepali listening benchmark on real Android hardware.

## Candidate models to evaluate

1. Matcha-TTS Nepali by sandipghimire: multi-speaker model with female speaker ID 0 and male speaker ID 1, 22.05 kHz, trained on AI4Bharat Rasa, with a Nepali G2P frontend. The model card lists an ONNX fine-tuning export in `finetune_balanced/matcha_nepali_ft_best_e2e.onnx`. Evaluate its actual exported graph, vocoder requirements, license notices, memory footprint, CPU latency, and pronunciation before integration. Model card: https://huggingface.co/sandipghimire/matcha-tts-nepali
2. Nepal Get Online ngo-nepali-tts-v1: promising reported male/female quality and benchmark results, but the 0.6B model and approximately 2.32 GiB bf16 weights make it unsuitable as the default target for older Android phones unless a substantially smaller quantized mobile runtime is proven. Model card: https://huggingface.co/nepalgetonline/ngo-nepali-tts-v1
3. Kritrim-lab Swar S1: experimental single female voice, CPU runnable, but PyTorch checkpoints and documented limitations mean it is a research candidate, not yet a drop-in Android TTS engine. Model card: https://huggingface.co/Kritrim-lab/swar-s1

### Additional research candidate (not approved for integration)

4. Imbatmann Matcha-TTS Nepali multispeaker v5.1: its model card describes two speakers (speaker 0 male, speaker 1 female), a 22.05 kHz output, and includes reference samples and known limitations. The repository currently requires accepting access conditions before downloading its files, and the published recipe is a PyTorch checkpoint plus HiFi-GAN rather than a verified Android-ready ONNX package. Treat it as a listening/research candidate only; do not ship it or claim its quality until its sample audio is reviewed, access/licensing terms are checked, and a mobile ONNX export is independently validated. Model card: https://huggingface.co/Imbatmann/matcha-tts-nepali-multispeaker-v5p1

## Fixed listening benchmark

Every candidate must synthesize the exact same Nepali text set, including:
- common conversational and respectful forms;
- retroflex and aspirated consonants;
- conjuncts such as क्ष, त्र, ज्ञ, श्र;
- anusvara, chandrabindu, visarga, and punctuation;
- numbers, dates, currency, and common English brand names written in Devanagari;
- long paragraphs and mixed sentence lengths.

Collect blind listener ratings separately for female and male voices: pronunciation correctness, naturalness, clarity, pleasantness, loudness without clipping, and fatigue after several minutes. Keep raw WAV samples and a written evaluation record. Automated ASR error rates are useful screening signals, not a substitute for human listening.

## Android compatibility targets

- Preserve the existing app-private model download approach; do not bundle very large voice files in the APK.
- Test the minimum supported Android API, Android 8/10/12/14/16, ARMv7 and ARM64 devices, low-memory devices, and common screen-reader settings.
- Keep ABI filters only for architectures actually shipped by every native dependency. Never claim universal compatibility without a successful device/ABI matrix.
- Preserve the Android TextToSpeechService contract, request cancellation, audio callback chunk alignment, and TalkBack priority.
- A Nepali-only engine must not be recommended as the phone-wide default unless it can safely fall back for non-Nepali TalkBack utterances.
- Keep minSdk at the lowest level supported by Sherpa-ONNX, Piper phonemizer, and all native libraries; verify before lowering it.

## Release gate

Do not publish a new APK as a voice-quality upgrade until:
1. female and male sample identities are verified;
2. the same benchmark is compared against Google and Chitwan baselines;
3. there are no silent, clipped, garbled, or missing-audio cases;
4. model download, checksum, extraction, and reinstall tests pass;
5. TalkBack continues speaking and can interrupt app speech;
6. APK builds and native ABI contents are verified in CI.
