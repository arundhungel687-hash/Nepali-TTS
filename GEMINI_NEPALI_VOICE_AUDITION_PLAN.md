# Gemini Nepali voice audition plan

Updated: 2026-12-31

## Purpose

Select a genuinely pleasant, clear Gemini Cloud TTS voice for Nepali reading. The user's preferred voice should be chosen by listening to Nepali output, not by assuming a voice is suitable from its English demo, gender label, or marketing description.

This plan does not claim any candidate has already passed Nepali listening tests. No paid requests were made while writing this document.

## Candidate shortlist

The official Gemini 3.8 voice catalogue exposes 30 prebuilt voices. Based on Google's published gender and short character descriptions, use this small first-pass audition set:

| Candidate | Published gender | Published character | Why audition |
|---|---|---|---|
| Erinome | Female | Clear | First female clarity candidate |
| Vindemiatrix | Female | Gentle | First female gentle/narration candidate |
| Aoede | Female | Breezy | Compare lighter, conversational tone |
| Leda | Female | Youthful | Compare youthful voice quality |
| Charon | Male | Informative | First male narration candidate |
| Iapetus | Male | Clear | First male clarity candidate |
| Algieba | Male | Smooth | Compare smooth male tone |
| Sadaltager | Male | Knowledgeable | Compare mature/informative male tone |

These are only audition candidates. A "clear" or "smooth" English voice description does not prove clear Nepali articulation. Google also offers 2,000+ Extended Voice Library voices; those should be searched for Nepali locale/accent metadata through the Voices API and then listened to with the same benchmark. The API's documented list filters are only voice type and text search; it does not accept language or gender filters, so retrieve pages and filter returned metadata client-side.

## Audition protocol

Use the repository's fixed 72-sentence Nepali benchmark (voice-evaluation/nepali-benchmark-v1.txt). For each candidate:
1. Use the exact same model, transcript and style settings.
2. Record the provider's exact voice ID, model ID, language/accent metadata and generation settings.
3. Listen to the complete recording, not only the first sentence.
4. Mark vowel and matra clarity; aspirated/retroflex distinctions; conjuncts (क्ष, त्र, ज्ञ, श्र, स्त्र); anusvara/chandrabindu/visarga; Nepali words; numbers; punctuation and sentence endings.
5. Specifically listen for repeated words, missing syllables, clipped word endings, scratchy/chirpy artifacts, unnatural pauses and accent drift.
6. Compare female candidates with female candidates and male with male; do not compare only by loudness.
7. Keep the user's final preference as the deciding factor after intelligibility and correctness gates.

## First-pass style

Start with a restrained neutral narration style, not an emotional prompt. Only after selecting a voice should a gentle/warm style be compared. Do not add English instructions into the transcript field because Gemini TTS treats transcript text verbatim and may speak those instructions aloud; use speech metadata for delivery instructions.

## Model comparison

- gemini-3.8-flash-tts: first choice for the quality-focused audition because Google positions it for fidelity, nuanced acting, difficult pronunciation and regional dialects.
- gemini-3.8-flash-lite-tts: compare only after the preferred voice is known; it is positioned for lower latency, throughput, cost efficiency and everyday read-aloud.

Measure time-to-first-audio and chunk gaps separately from voice quality. Regional us and eu endpoints may reduce time-to-first-audio compared with global; benchmark actual network conditions from Nepal before selecting an endpoint. Do not assume the geographically nearest region is automatically fastest.

## Product and privacy gates

- Online Gemini speech is a cloud feature. Text sent for reading leaves the phone and is processed by the provider.
- Do not send user text or make paid requests until the user explicitly authorizes the service and its data handling.
- Keep credentials on a trusted backend; never embed API keys or service-account secrets in the Android app.
- No live synthesis, voice-library API call, project creation, billing enablement or paid CI request is authorized by this plan.
- The phone-wide IBM Eloquence default and Android TalkBack service remain independent of cloud connectivity.
- Offline playback of a completed cached utterance is allowed only as an exact cache hit for the same transcript, voice ID and model/settings version. It does not enable fresh Gemini synthesis offline.

## Official documentation

- Gemini 3.8 Flash TTS model: https://docs.cloud.google.com/gemini/platform/models/gemini/3-8-flash-tts
- Generate speech and list voices: https://docs.cloud.google.com/gemini/platform/models/text-to-speech
- Voice gender and descriptions: https://docs.cloud.google.com/text-to-speech/docs/gemini-tts
