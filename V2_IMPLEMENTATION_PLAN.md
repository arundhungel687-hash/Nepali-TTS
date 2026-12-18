# Nepali TTS V2 — implementation plan

This branch is the isolated V2 development line. The working `main` branch and its installed V1 APK remain unchanged.

## Goal

Build an Android **system TextToSpeech engine** for Nepali that works offline after voice-model installation, is selectable in Android Text-to-speech settings, and can be used by TalkBack and other apps. The companion app will provide accessible voice selection, preview, speed, diagnostics, and stop controls.

## Verified model candidates (18 December 2026)

1. **Piper Google Nepali (Nepal), medium** — 22,050 Hz, 18 speaker IDs, model file about 76.8 MB. The voice catalogue labels the collection female, so do not assume it provides a male voice. Listen to each speaker sample and select suitable voices.
2. **Piper Chitwan Nepali (Nepal), medium** — one speaker, about 63.2 MB. The catalogue identifies it as male; test pronunciation and audio quality.
3. **Seto Bagh Nepali, medium (community model)** — 18 speakers and catalogue metadata indicates female and male samples. Its OpenRAIL licence and redistribution conditions must be reviewed before bundling or distributing it.

Model metadata and samples:
- https://piperhub.org/voices/language/ne/
- https://piperhub.org/model/google-nepali-np-medium/
- https://piperhub.org/model/seto-bagh-nepali-ne-medium/
- https://github.com/rhasspy/piper/blob/master/src/python_run/piper/voices.json

## Runtime and Android integration

Use **sherpa-onnx** for on-device neural inference. Its documentation already lists a converted Nepali Piper medium model, an Android TTS Engine APK, and source code for the Android system-engine implementation:
- https://k2-fsa.github.io/sherpa/onnx/tts/all/Nepali/vits-piper-ne_NP-google-medium.html
- https://github.com/k2-fsa/sherpa-onnx/tree/master/android/SherpaOnnxTtsEngine

Do not merely call Android's `TextToSpeech` API from the companion app: that only speaks inside the app and does not make this app a system TTS engine. V2 must implement Android's `TextToSpeechService` / `onSynthesizeText` integration (or adapt the upstream sherpa-onnx TTS Engine implementation) and declare the TTS service correctly in the manifest.

## Accessibility and quality acceptance tests

- Engine appears in Android Text-to-speech output settings and can be selected as the default.
- TalkBack reads Nepali text in Settings, apps, web pages, and editable controls.
- Stop/cancel interrupts speech promptly; focus changes do not leave app audio masking TalkBack.
- No network is needed for synthesis after model files are installed.
- Test Nepali conjuncts, मात्रा, punctuation, numbers, dates, English mixed into Nepali, long paragraphs, and text chunk boundaries.
- Compare voice samples on a Samsung Galaxy A23 for naturalness, intelligibility, latency, memory use, and battery impact.
- Do not label voices male/female until the actual samples have been listened to and verified.

## Current status

- V2 branch created from the known-good V1 main branch.
- V1 main branch is not modified.
- This file records the verified technical route; it is not a claim that the V2 engine or APK is already built.
