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
