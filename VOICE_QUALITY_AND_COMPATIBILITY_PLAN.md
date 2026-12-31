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


## Research comparison (reviewed 2026-12-31)

| Candidate | Female + male | Evidence and strengths | Main risk | Decision |
|---|---|---|---|---|
| sandipghimire Matcha-TTS Nepali | Yes: speaker 0 female, speaker 1 male | 20.9M-parameter Matcha model; 22.05 kHz; Nepali G2P; CC-BY-4.0 model card; a separate end-to-end ONNX export is listed in `finetune_balanced/`. | Published validation Whisper CER is about 0.41–0.44, which is not strong enough to assume accurate pronunciation. The ONNX export's exact graph inputs, size, vocoder inclusion, and Android CPU cost still need verification. | **First mobile-oriented candidate to audit**, not approved for release. |
| Nepal Get Online NGO Nepali TTS v1 | Yes: built-in `nepal_female` and `nepal_male` | 0.6B Qwen3-TTS fine-tune; 21.96 hours of curated Nepali speech; Apache-2.0; model card reports 2.43% male / 2.73% female pure-Nepali round-trip CER on its own 40-sentence held-out set. | About 2.32 GiB bf16 weights plus speech tokenizer; no verified small Android/ONNX deployment. Reported CER is the publisher's ASR-based benchmark, not independent listening evidence. | **Highest-priority quality reference**, but not suitable for older phones as currently packaged. Investigate quantization only after mobile feasibility is proven. |
| Imbatmann Matcha v5.1 | Yes: speaker 0 male, speaker 1 female | Updated 2026-09-08 release with denoised/split male recordings and example WAV files. | Access gate; model is a PyTorch checkpoint plus HiFi-GAN; not a verified Android export. | Listening/research candidate only. |
| Kala v0.4 | Current integrated speaker IDs 1 and 2 are female | Existing offline ONNX Android path, pinned checksum, G2P and punctuation-aware inference. | User reports some scratchy/chirpy texture and wants clearer, more natural speech; no male voice in the currently integrated human speakers. | Keep as experimental female option while quality is improved; do not claim it is the final best voice. |
| Google Piper Nepali / Chitwan Piper | Google female baseline; Chitwan male baseline | Existing offline Android-compatible Piper path and real-device baseline. | User wants a more natural and pleasant voice; these remain fallback voices pending comparative listening. | Preserve as fallbacks; do not remove. |

### Model-selection rules


| Naamche Labs Swar | Yes: ready female Maya and male Aarav presets; also voice cloning | F5-TTS based Nepali/English model; published NepTTS-Bench reports studio pronunciation error 2.92 and Maya 4.52 on 205 sentences. | Main model is a PyTorch checkpoint; no verified Android-ready TTS ONNX/LiteRT package. Its separate ONNX folder is Kriti speech recognition, not proof that the TTS model itself runs on Android. Voice-cloning requires permission. | **High-priority listening candidate**; compare its supplied Maya/Aarav samples, then investigate mobile conversion only if quality justifies it. Model card: https://huggingface.co/Aarjan/swar |

- A model-card quality score is a screening signal only. The final choice must be based on identical Nepali benchmark text, raw audio review, and actual Android-device playback.
- The Qwen3-based NGO model currently leads on its publisher-reported held-out ASR metrics, but its 2.32 GiB bf16 footprint makes it a poor direct fit for the Galaxy A23 and older low-memory devices. Do not put it in the APK or start a multi-gigabyte phone download.
- The smaller Matcha architecture is the practical next experiment because it has both gender-labelled speakers, an existing Nepali frontend, and an ONNX export listing. Before using it in the app, inspect the actual ONNX graph and checksum, determine whether the vocoder is embedded, benchmark memory and first-read latency, and compare audio with Kala, Google, and Chitwan.
- Do not infer that a speaker is male or female from its ID or a name. Confirm by listening to the actual reference WAV before exposing it as a selectable voice.
- Keep female and male selection independent in the app. A voice-quality upgrade must not change TalkBack's phone-wide default engine or compromise non-Nepali screen-reader speech.
