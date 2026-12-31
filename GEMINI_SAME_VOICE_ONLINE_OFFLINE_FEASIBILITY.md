# Gemini same-voice online/offline feasibility

Reviewed: 2026-12-31

## User requirement

The preferred product behavior is one and the same Gemini voice identity when connected and disconnected. Do not quietly substitute a different offline voice and describe it as Gemini. Preserve this as the primary research requirement.

## Verified official Google distribution

The current official Gemini TTS documentation describes Gemini 3.8 Flash TTS and Flash-Lite TTS as models called through the Gemini platform API. The documented interfaces are `generateContent` and `streamGenerateContent`; streaming returns PCM audio chunks. Voice selection accepts prebuilt voice names, Extended Voice Library IDs, and supported designed/remixed/replicated voice identifiers. The published model card describes distribution through API/product channels. The official material reviewed does not publish downloadable model weights, a local Android inference runtime, or an offline deployment package for these Gemini TTS models.

References:
- https://docs.cloud.google.com/gemini/platform/models/gemini/3-8-flash-tts
- https://docs.cloud.google.com/gemini/platform/models/text-to-speech
- https://docs.cloud.google.com/gemini/platform/models/text-to-speech/migration-guide
- https://deepmind.google/models/model-cards/gemini-3-8-audio/

## Current conclusion

An exact Gemini voice can be used online through the documented API, but exact same-model offline synthesis cannot currently be implemented from the publicly documented distribution. A voice ID is a selector for the hosted service; it is not a downloadable voice model. Saving generated WAV/PCM clips can replay only text that has already been synthesized and cached. It cannot synthesize new arbitrary Nepali text while offline.

Do not:
- extract or reverse-engineer assets from the Gemini app;
- bypass service or licensing restrictions;
- claim a locally trained/similar voice is the actual Gemini voice;
- embed a billable Google API key in the APK;
- enable paid Google Cloud usage, create a billable project, or incur charges without the user's explicit authorization.

## Product architecture, in priority order

1. **Gemini Online (exact voice):** use the official Gemini TTS API and the user's chosen voice ID. Prefer streaming PCM so speech can start before the full response is downloaded. Buffer safely, handle network loss/timeouts, and keep the Android TTS/TalkBack service responsive. Streaming can reduce waiting on a slow link but cannot guarantee uninterrupted playback if the connection is too slow or drops.
2. **Same-voice cache (limited offline benefit):** optionally cache successfully generated speech segments locally, keyed by exact text, voice ID, language/style settings, and model version. Reuse only exact cache hits offline. Clearly tell the user that uncached/new text cannot be synthesized offline by Gemini.
3. **Exact offline Gemini model (research gate):** periodically re-check official Google releases for downloadable weights, on-device SDK/runtime, licensing and supported ARM64 execution. Only implement if Google officially provides a compatible distribution and terms permit it.
4. **Offline fallback (only if needed):** until step 3 becomes real, retain the existing offline voices as a separately named fallback. Never label them Gemini. The app should clearly announce when it has switched away from the Gemini voice. The user prefers not to need this separate model, so do not promote it as an equivalent solution.

## Integration prerequisites

- First implement a non-billable design/prototype boundary and tests; do not call a paid API during CI.
- A secure backend must hold credentials. No API keys or service-account secrets in the Android APK or repository.
- Before connecting a paid Gemini TTS account or sending user text to a paid service, obtain explicit user authorization for billing and data handling.
- Support network status, request cancellation, streaming backpressure, reconnect/retry, partial audio cleanup, and a visible/accessible status message.
- Preserve the existing phone-wide IBM Eloquence default and TalkBack behavior. Do not instruct the user to change the system default TTS engine.
- Do not remove existing offline voices until exact same-voice offline deployment is officially supported and tested on the Galaxy A23 and lower-resource Android devices.

## Acceptance tests

- The exact same Gemini voice identifier is used on every online request and cached segment.
- A streaming request begins playback incrementally and remains cancellable by TalkBack or the app stop control.
- Slow and interrupted network tests produce an accessible, honest status message; no false claim that Gemini is working offline.
- Offline mode replays only exact cached utterances, otherwise clearly identifies that fresh Gemini synthesis needs a connection.
- No API credentials appear in APK contents, Git history, logs, or client configuration.
- No paid requests are made in CI.
- Any claimed exact offline Gemini capability must be backed by an official downloadable model/runtime, its license/terms, and real-device inference evidence.


## New finding: Gemini Nano / ML Kit on-device GenAI TTS (reviewed 2026-12-31)

Google now documents an ML Kit GenAI Text to Speech API backed by Gemini Nano/AICore. It downloads an on-device voice model and synthesizes audio locally, so it is a real offline generative TTS route on supported phones. However, it is **not the same cloud Gemini 3.8 Flash TTS model or its selectable voice identity**; it is a distinct on-device API and voice set.

Official ML Kit TTS documentation currently lists:
- Supported phones: Pixel 8–11 and Samsung Galaxy S25/S26/Z Fold8/Z Flip8 family (as listed in the current documentation).
- Supported locales include Hindi but do not include Nepali (ne-NP).
- Seven voice presets (star02, star04, star05, star08, star11, star12, star13), not the Gemini Cloud TTS voice library.
- SDK is alpha (1.0.0-alpha2), requires minSdk 26, latest Google Speech Recognition & Synthesis app.
- Voice model can be downloaded on supported devices and used for on-device inference; checkStatus reports unsupported device/locale reasons.

For this project the user's Samsung Galaxy A23 is not on the supported-device list, and Nepali is not on the supported-language list. Therefore do not add this SDK as the main Nepali engine, do not raise minSdk just for it, and do not claim it solves the user's offline requirement. It may be kept as a future research item if Google expands device and Nepali support, but even then its voice identity would not automatically match Gemini Cloud TTS.

Official references:
- https://developers.google.com/ml-kit/genai/text-to-speech/android
- https://developer.android.com/ai/gemini-nano


## Updated official Gemini TTS voice-library findings (2026-12-31)

The current Gemini 3.8 documentation adds important voice-selection options:
- Gemini 3.8 Flash TTS is the higher-fidelity option; Gemini 3.8 Flash-Lite TTS is positioned for lower latency, throughput and everyday read-aloud workloads.
- Both models support 30 prebuilt voices and an Extended Voice Library of 2,000+ curated voices. The Voices API `list` operation returns voice IDs and metadata such as language code, accent, gender, pitch, persona and description. It returns at most 50 per page; supported list filters are voice type and text search, not direct language/gender metadata filters.
- Gemini voices are described as multilingual, but Extended Voice Library voices are anchored to a primary locale/accent and may sound most authentic in that locale. Therefore the app must not infer Nepali-native pronunciation from a generic voice's gender or English-language demo. Candidate voices must be auditioned with the same fixed Nepali benchmark before recommendation.
- Voice design and voice remixing can create stored project voice IDs that are reusable with Gemini 3.8 TTS. These IDs are hosted-service selectors, not downloadable model weights. Voice replication requires reference audio and consent; do not replicate anyone's voice without explicit consent.
- The documented TTS endpoints are `generateContent` and `streamGenerateContent`. Unary output is WAV (16-bit PCM, 24 kHz, mono) by default; streaming output is raw PCM. The model supports Nepali among 132 languages according to the model documentation.

## Concrete safe integration contract (no credentials or paid requests)

- Model candidates for future online read-aloud: `gemini-3.8-flash-tts` for maximum fidelity and `gemini-3.8-flash-lite-tts` for a latency/cost comparison. Do not select one permanently until native Nepali listening tests are done.
- The client sends only the text, chosen voice ID, locale/style settings and a request ID to an authenticated project backend. The backend owns Google credentials and returns a stream of PCM chunks plus completion/error state. Never ship a Google API key or service-account credential in the APK.
- Use an app-only online reader initially. Keep `NepaliTtsService` independent of network calls so Android system TTS, TalkBack and other apps do not block on connectivity.
- Stream playback must use a bounded queue, sample-rate/channel validation, cancellation propagation and cleanup of incomplete output. Do not announce success until the first valid audio chunk is playable; do not cache incomplete streams.
- Cache key: normalized exact transcript + exact voice ID + model ID/version + language + style settings + audio format. Only a fully completed response can be cached. A cache hit may replay offline; a cache miss must say that a connection is required for new Gemini speech.
- The voice-selection UI must display the provider voice ID/name and distinguish cloud Gemini voices from local offline voices. A local voice that merely resembles a Gemini voice must never be labelled as the same Gemini voice.
- Before any live integration: user must explicitly authorize paid service use and text transmission; a backend owner must provide an authenticated endpoint. Until then, implement no live request, no secret, no billing activation and no paid CI call.

## Native Nepali voice evaluation gate

Before presenting a Gemini voice as the recommended Nepali voice, compare candidate IDs with the repository's fixed 72-sentence benchmark. Record:
1. exact voice ID, model ID and generation settings;
2. native-speaker listening notes for vowel/matra/conjunct correctness, number reading, sentence prosody and Nepali accent;
3. audio onset latency and chunk-gap measurements under stable, slow and interrupted network conditions;
4. whether any words are skipped, repeated, clipped or have scratchy/chirpy phrase endings.

A voice is not accepted based only on the provider's generic voice description, gender metadata, English demo, or automated ASR score.

Additional official references:
- https://docs.cloud.google.com/gemini/platform/models/gemini/3-8-flash-tts
- https://docs.cloud.google.com/gemini/platform/models/text-to-speech
- https://docs.cloud.google.com/gemini/platform/models/text-to-speech/voice-design
- https://docs.cloud.google.com/gemini/platform/models/text-to-speech/voice-remixing
- https://docs.cloud.google.com/gemini/platform/models/text-to-speech/migration-guide

## Pricing checkpoint for the 2027-01-01 transition (reviewed 2026-12-31)

Google's current public Model Garden pricing page shows a dated price transition for Gemini 3.8 TTS. The promotional/through-2026-12-31 rates are listed separately from the rates starting 2027-01-01:

| Model | Through 2026-12-31 | Starting 2027-01-01 |
|---|---:|---:|
| Gemini 3.8 Flash TTS text input | $0.50 / 1,000,000 count | $1.00 / 1,000,000 count |
| Gemini 3.8 Flash TTS audio output | $9.00 / 1,000,000 count | $18.00 / 1,000,000 count |
| Gemini 3.8 Flash-Lite TTS text input | $0.50 / 1,000,000 count | $1.00 / 1,000,000 count |
| Gemini 3.8 Flash-Lite TTS audio output | $6.00 / 1,000,000 count | $12.00 / 1,000,000 count |

The pricing page describes these as model usage counts; do not convert them into a per-character or per-minute estimate without confirming the applicable billing metric and the user's actual project billing configuration. The TTS pricing documentation currently states no free usage allowance for Gemini 3.8 Flash TTS. Rates, availability and billing scope can change, so re-check immediately before any live integration.

**Project rule:** do not create a Google Cloud project, enable billing, send user text, list paid voice-library resources, or generate any live audio until the user explicitly approves the paid service and data transmission. CI must remain non-billable.

Official pricing references:
- https://cloud.google.com/model-garden/pricing
- https://cloud.google.com/text-to-speech/pricing
