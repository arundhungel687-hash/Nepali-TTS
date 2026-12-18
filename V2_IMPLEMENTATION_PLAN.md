# Nepali TTS V2 — implementation plan

This branch is the isolated V2 development line. The working `main` branch and its installed V1 APK remain unchanged.

## Goal

Build an Android system TextToSpeech engine for Nepali that works offline after voice-model installation, is selectable in Android Text-to-speech settings, and can be used by TalkBack and other apps. The companion app will provide accessible voice selection, preview, speed, diagnostics, and stop controls.

## Verified Nepali model candidates

### First test model: Piper Chitwan Nepali (Nepal), medium

- One speaker; 22,050 Hz output.
- Sherpa-ONNX publishes a converted model and an Android TTS Engine APK for both arm64-v8a and armeabi-v7a.
- The model page includes Kotlin and Java inference examples and the model archive.
- This is the first model to test because it is the agreed male-voice starting candidate. The speaker's actual perceived gender and pronunciation still need listening tests; metadata alone is not a substitute for listening.

Official model and Android engine:
- https://k2-fsa.github.io/sherpa/onnx/tts/all/Nepali/vits-piper-ne_NP-chitwan-medium.html
- https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-ne_NP-chitwan-medium.tar.bz2
- https://github.com/k2-fsa/sherpa-onnx/tree/master/android/SherpaOnnxTtsEngine

### Second candidate: Piper Google Nepali (Nepal), medium

- 18 speakers; 22,050 Hz output.
- Also has a Sherpa-ONNX Android TTS Engine build.
- Test its speaker IDs and samples before assigning female/male labels or selecting defaults.

Official model:
- https://k2-fsa.github.io/sherpa/onnx/tts/all/Nepali/vits-piper-ne_NP-google-medium.html

## Android integration route

Sherpa-ONNX documents an Android TTS Engine application and publishes model-specific Android APKs. We will inspect and adapt the upstream `SherpaOnnxTtsEngine` implementation rather than only invoking Android's `TextToSpeech` API from the existing Activity. The latter would only speak inside the companion app and would not register this app as a system TTS engine.

The system engine must correctly implement Android's TTS service lifecycle, synthesis callbacks, cancellation, audio format handling, and engine metadata. Model files must be stored locally; once installed, synthesis must not require network access.

## Accessibility and quality acceptance tests

- Engine appears in Android Text-to-speech output settings and can be selected as the default.
- TalkBack reads Nepali text in Settings, apps, web pages, and editable controls.
- Stop/cancel interrupts speech promptly; focus changes do not leave app audio masking TalkBack.
- No network is needed for synthesis after model files are installed.
- Test conjuncts, मात्रा, punctuation, numbers, dates, English mixed into Nepali, long paragraphs, and text chunk boundaries.
- Test on a Samsung Galaxy A23 for naturalness, intelligibility, latency, memory use, and battery impact.
- Do not label voices male/female until the actual samples have been listened to and verified.

## Build automation

The GitHub Actions workflow now builds on pushes to both `main` and `nepali-tts-v2`. Artifacts are named with the branch name so V1 and V2 builds are not confused.

## Current status

- V2 branch created from the known-good V1 main branch.
- This plan is committed on V2.
- Chitwan model and Sherpa-ONNX's published Android TTS Engine path are confirmed by upstream documentation.
- V2 has not yet integrated the engine or produced a new V2 APK. Build success will be reported only after an actual build and test.


## Upstream engine APK available for early device validation

As of 2026-12-18, the upstream APK-engine catalogue lists model-specific Android TTS Engine packages for sherpa-onnx 2.0.3, including both Nepali Chitwan medium and Nepali Google medium for arm64-v8a. These are independent upstream engine APKs, not builds of this repository; they can be used as a temporary device/model validation route, but must not be mislabeled as our branded Nepali-TTS V2 APK.

Catalogue: https://k2-fsa.github.io/sherpa/onnx/tts/apk-engine.html

The Chitwan model has one speaker. The Google medium model has 18 speakers. Speaker gender must be established from the official audio samples before the app exposes male/female labels. The user's Galaxy A23 is expected to use an ARM64 variant; verify the exact device ABI before installation if needed.

## Next implementation gate

Do not add a manifest service declaration until the matching Sherpa-ONNX TtsService, engine implementation, metadata XML, model configuration, and native runtime dependencies are integrated together. A manifest-only declaration would create a broken/nonexistent service. The next code change must bring in the upstream engine implementation and adapt its model configuration, then run CI and inspect the resulting APK before calling it ready.


## Model archive verification result — 2026-12-18

The new GitHub Actions workflow `Verify Nepali TTS Models` completed successfully on the V2 branch (run 50241369310). Its report confirms:
- Chitwan medium: ONNX model present (reported 61 MB) and `tokens.txt` present.
- Google medium: ONNX model present (reported 74 MB) and `tokens.txt` present.
- Both model archives passed file-presence checks.

This is an archive/file-integrity gate only. It does not prove that the models load in Sherpa-ONNX, synthesize audio, or work as an Android system engine. Those tests remain required.

## Upstream Android engine integration findings

Inspection of the official upstream Android project confirms that a working engine is more than a manifest entry. Its application module includes:
- The complete `TtsService` implementation and related Kotlin/Android activities.
- Android TTS service metadata (`res/xml/tts_engine.xml`) and the required voice-data/configuration flows.
- The Sherpa-ONNX runtime plus the Piper phonemizer dependency (`com.github.csukuangfj.piper-phonemize:piper-phonemize:v1.6.1`) for models without a lexicon.
- The model-specific configuration and model files, with the matching runtime/native libraries packaged for the target ABI.

The upstream Gradle project currently uses Android Gradle Plugin 8.2.0, Kotlin 1.9.0, compileSdk 34, and minSdk 21. The current repository's simple Activity wrapper does not yet contain these engine components. Integration must therefore be done as a complete, compatible upstream-engine adaptation, not by adding only a service declaration or dependency.

Official upstream project:
https://github.com/k2-fsa/sherpa-onnx/tree/master/android/SherpaOnnxTtsEngine

## Immediate next gates

1. Bring the complete upstream TTS engine implementation and its resource/configuration files into the V2 branch, preserving the existing V1 branch.
2. Resolve and verify the Sherpa-ONNX and Piper phonemizer Android runtime dependencies for arm64-v8a.
3. Configure the Chitwan model first and add the Google multi-speaker model only after inference and speaker-sample tests.
4. Run CI to build the actual engine APK; inspect its manifest, package contents, ABI, and size.
5. Test installation, engine selection, TalkBack speech, and cancellation on a physical Samsung Galaxy A23. Do not call the APK complete before these tests pass.


## Upstream APK structural validation — 2026-12-18

The workflow `Validate upstream Nepali TTS engines` (run 50242991866) completed successfully. It downloaded both official Sherpa-ONNX 2.0.3 ARM64 APKs and verified that each package contains:
- Android's `TextToSpeechService` implementation in its DEX bytecode.
- ARM64 native runtime libraries.

The validation artifacts are named `Upstream-Nepali-TTS-test-APKs-not-custom-V2` and are retained until 2027-01-01. They are upstream reference/test packages only, not our custom V2 application. This check establishes APK structure, not successful installation, speech quality, gender identity, or TalkBack cancellation on the user's phone.

The first validation attempt used an unreliable text extraction of Android's binary manifest and failed. The check was corrected to inspect DEX bytecode for the TTS service class and the APK ZIP for ARM64 libraries; the corrected workflow passed.

## Current build distinction

The repository's ordinary `Build Nepali TTS APK` workflow still builds the existing lightweight Activity wrapper. A successful CI build of that wrapper is not evidence that the Sherpa-ONNX engine is integrated. The full upstream engine requires its native runtime to be compiled for Android and packaged with the Kotlin engine, resources, phonemizer, and selected model. The next implementation must target that full build pipeline, not just repeat the wrapper build.


## Android runtime dependency verification — 2026-12-18 (follow-up)

Further inspection of the current upstream Sherpa-ONNX Android Java demo and JVM API documentation identified the Android runtime artifact separately from the plain JVM API:

- Android runtime/AAR dependency used by the upstream Android Java demo: `com.github.k2-fsa.sherpa-onnx:sherpa-onnx:v2.0.4` (JitPack).
- The `sherpa-onnx-jvm` artifact alone is not sufficient for Android; the JVM API documentation explicitly states that platform native libraries are also required.
- The upstream TTS engine app currently declares Piper phonemizer `com.github.csukuangfj.piper-phonemize:piper-phonemize:v1.6.1` and uses JitPack.
- The current repository already uses AGP 8.7.3, which matches the upstream Android Java demo's AGP 8.7.3; the TTS Engine UI module uses older AGP 8.2.0/Kotlin 1.9.0 and Compose dependencies, so its UI should not be copied wholesale into this app.

References inspected:
- https://github.com/k2-fsa/sherpa-onnx/blob/master/android/SherpaOnnxJavaDemo/app/build.gradle
- https://github.com/k2-fsa/sherpa-onnx/blob/master/android/SherpaOnnxJavaDemo/settings.gradle
- https://github.com/k2-fsa/sherpa-onnx/blob/master/android/SherpaOnnxTtsEngine/app/build.gradle.kts
- https://github.com/k2-fsa/sherpa-onnx/blob/master/sherpa-onnx/java-api/README.md

Important unresolved integration gate: the upstream TTS service source currently implements an empty `onStop()` and does not check the return value from `SynthesisCallback.audioAvailable()`. The custom V2 service must add per-synthesis cancellation and stop forwarding generated audio after cancellation. Do not copy that method unchanged.

No application runtime dependency or service has been committed by this inspection-only step. The next implementation change must include the Android runtime artifact, Piper phonemizer, complete TTS service and voice-data activities, a Chitwan model loader/installer, service metadata, and cancellation handling together; then CI must verify the APK's manifest, DEX, and ABI libraries.

## Dual-voice Nepali model decision — 2026-12-18

A fresh comparison of the currently listed Nepali Piper models resolves the earlier gender uncertainty:

- **Chitwan medium** is listed as a single male voice (gender estimate based on sample pitch), 22,050 Hz. This is the preferred male option.
- **Google medium** is listed as an 18-speaker female voice set (gender estimate based on sample pitch), 22,050 Hz. This is the preferred female option. The 18 speaker IDs are 0–17; expose them as selectable female voice variants only after listening and device testing.
- Both are official Piper models from rhasspy/piper-voices and are MIT-licensed according to the model catalogue. The gender labels are catalogue estimates from sample pitch, not verified speaker self-identification.
- The community Seto Bagh model lists 18 mixed male/female speakers, but is from a different publisher and uses the OpenRAIL license. It is not selected for the first V2 release; licensing and technical compatibility would need separate review.

This means V2 should integrate **both official Chitwan and Google medium models** rather than expect the Google model alone to provide male and female voices. Both models must be installed locally for offline operation. The app should expose a simple Male / Female selection, with one male Chitwan voice and selectable Google female variants, while retaining the existing TalkBack stop/cancel acceptance test.

Evidence reviewed:
- https://piperhub.org/model/chitwan-nepali-np-medium/
- https://piperhub.org/model/google-nepali-np-medium/
- https://piperhub.org/voices/language/ne/
- https://k2-fsa.github.io/sherpa/onnx/tts/all/Nepali/vits-piper-ne_NP-chitwan-medium.html
- https://k2-fsa.github.io/sherpa/onnx/tts/all/Nepali/vits-piper-ne_NP-google-medium.html

Implementation impact: the engine configuration must support switching between two independently configured OfflineTts model instances (or safely recreate the active instance when the selected voice family changes). Do not assume the existing single-model TtsEngine globals are sufficient. Model archives must be downloaded/installed once, verified by checksum/file presence, and loaded from app-private storage so synthesis itself works without network.

## Source-level integration review — 2026-12-18 (follow-up)

A source-level review of the upstream `SherpaOnnxTtsEngine` implementation identified several concrete adaptation requirements:

- The upstream `TtsEngine` is a process-wide singleton with one `OfflineTts?` instance and one set of model-path fields. It is not already a dual-model voice manager. V2 must own two model configurations (Chitwan and Google) and serialize model switching/synthesis safely; the selected Google speaker ID must be kept separate from the Chitwan speaker ID.
- The upstream engine's example configuration initializes its model paths to `null` and demonstrates asset-backed initialization. V2's models are large downloads, so the custom implementation must use the file-backed `OfflineTts(config=...)` constructor and explicit absolute paths under app-private storage. The `OfflineTts` API also exposes `free()`, so model switching must release the previous native instance only when no synthesis is still using it.
- Piper phonemization is initialized through `piperPhonemizeInitialize(context)`; phonemizer language is obtained from the active model. V2 must verify the Nepali voice code resolves correctly for both models and handle phonemization failures as a synthesis error rather than crashing the TTS service.
- The upstream callback-based generation API accepts an integer callback result (documented in source as 1=continue, 0=stop). The upstream service currently always returns 1 and ignores `SynthesisCallback.audioAvailable()` results. V2 cancellation must be checked inside the audio callback, return 0 immediately when stopped, and check the Android callback result before sending more audio.
- `TtsService.onStop()` is empty upstream. V2 needs a thread-safe active-synthesis cancellation signal, correctly scoped per request, and must avoid racing `callback.done()` / `callback.error()` against a cancelled request. This lifecycle needs Android API/device testing.
- The upstream app source contains its own Sherpa JNI wrapper (`Tts.kt`) and ships native libraries under `app/src/main/jniLibs`. The separately inspected JitPack Android AAR is an alternative packaging route, not something to blindly add on top of upstream JNI files. Before integration, choose exactly one runtime packaging route and verify the final APK contains the required ARM64 libraries without duplicate native symbols or excessive size.
- The upstream TTS app manifest registers `TextToSpeechService` and the `CHECK_TTS_DATA` / `INSTALL_TTS_DATA` activities. V2 must adapt these registration and voice-data flows to the custom `com.nepalitts.app` package, not copy upstream package authorities or application IDs.

This review is an implementation design checkpoint, not a code integration or APK build. No service, native runtime, or model installer has yet been committed to V2.


## Detailed upstream TTS API review — 2026-12-18

Reviewed the current upstream `TtsService.kt`, `TtsEngine.kt` and `Tts.kt` source files directly. This confirms the implementation shape and prevents a misleading partial integration:

1. `OfflineTts` supports both asset-backed and file-backed native initialization. Its constructor calls `newFromFile(config)` when `assetManager` is null, and exposes `sampleRate()`, `numSpeakers()`, `lang()`, callback generation, and `free()`. For downloaded models, V2 should construct explicit `OfflineTtsConfig` / `OfflineTtsModelConfig` file paths rather than use the upstream asset-only helper unchanged.
2. The upstream helper `getOfflineTtsConfig(modelDir, modelName, ...) builds VITS paths as `$modelDir/$modelName` and `$modelDir/tokens.txt`. This helper is convenient for assets but its generated paths must be checked before using it for absolute app-private directories; direct config construction is less ambiguous.
3. The TTS service starts synthesis with PCM 16-bit mono and `tts.sampleRate()`. It chunks generated PCM bytes by `callback.maxBufferSize`. V2 must check both its own cancellation flag and the Boolean return from `callback.audioAvailable(samples, offset, bytesToWrite)` before continuing; a cancelled request must make the Sherpa generation callback return 0.
4. The upstream implementation calls `callback.done()` after generation and its blank-text fast path. V2 needs one well-defined terminal callback path so `done()` and `error()` are not both sent, and `onStop() can safely cancel without an invalid late callback.
5. `TtsEngine.phonemize(text)` obtains the phonemizer voice from `tts.lang()` and throws if phonemization fails. The model's actual `lang()` value must be logged and checked against Nepali for both model variants. Do not hardcode a phonemizer locale without confirming the model metadata.
6. The upstream manifest registers a `TextToSpeechService` plus `GET_SAMPLE_TEXT`, `CHECK_TTS_DATA` and `INSTALL_TTS_DATA` activities, and TTS service metadata XML. V2's current manifest has none of these: it is only an Activity wrapper that calls an already-installed third-party eSpeak engine. Therefore it is not currently selectable as a standalone Android system TTS engine.
7. Upstream service supports languages by comparing Android language strings to model language codes. The Nepali engine must explicitly expose the correct Android language code `ne` and locale `ne-NP` consistently in `onIsLanguageAvailable`, `onLoadLanguage`, `onGetLanguage` and `onGetVoices`.

The current app's `MainActivity.kt` still creates `TextToSpeech(this, this, "com.redzoc.ramees.tts.espeak")` and routes app-button speech to that external engine. This is useful as a V1 diagnostic/test screen but is not the target V2 architecture. The V2 work must replace that dependency with the app's own registered service; it must not silently require the user to install eSpeak or alter the phone's IBM Eloquence default.

This source review is committed as a design checkpoint only. No Android service or model loader was added in this commit.


## Build configuration follow-up — 2026-12-18

The V2 build review found two Gradle configuration issues in sequence:

- The NDK ABI filter block was outside `defaultConfig`; it has been moved into `defaultConfig` in commit `06ed2c4`.
- The next CI attempt reached dependency resolution and stopped because AndroidX was not enabled. A root `gradle.properties` file was added in commit `b3c4519` with `android.useAndroidX=true` and `android.enableJetifier=true`.

The AndroidX correction is committed to `nepali-tts-v2`. A fresh workflow run for that exact commit is not yet visible in the Actions run list, so the correction is not yet CI-verified. Do not describe the APK build as successful until a run against commit `b3c4519` (or a later commit containing it) succeeds and the APK artifact is inspected.

## Integration safety note

The current upstream TTS engine source still relies on its own Kotlin JNI wrapper and packaged `sherpa-onnx-jni` native libraries; its engine module does not simply become functional by adding the JitPack AAR line to this repository. The upstream service also ignores callback cancellation. V2 integration must select one complete native-runtime packaging route and implement request-scoped cancellation before registering the Android TTS service. The existing V2 manifest and Activity are still the diagnostic wrapper and external-eSpeak client, not a standalone Nepali system TTS engine.


## V2 build #52 artifact inspection — 2026-12-18

- GitHub Actions run 50270262063 completed successfully for commit d17062d4e3f4ea4799f863526b06a60cd6751417.
- The workflow uploaded artifact Nepali-TTS-APK-nepali-tts-v2 (artifact ID 17213993856). The APK was downloaded and inspected from the artifact ZIP.
- The APK contains Sherpa-ONNX native libraries for arm64-v8a, armeabi-v7a, and x86_64, plus Piper phonemizer JNI libraries. This confirms the current Gradle dependency is packaging native runtime libraries; the earlier concern that no native libraries were packaged is resolved for this build.
- The APK does not contain the Nepali ONNX model files, and the current app manifest does not declare a TextToSpeechService. The current source still uses Android TextToSpeech to call the separately installed eSpeak package. Therefore this artifact is only a build/packaging milestone and is NOT the requested standalone offline Nepali system TTS engine.
- Next work: integrate the actual Sherpa OfflineTts service and model provisioning. Implement a cooperative cancellation flag checked between audio chunks; Android TextToSpeechService.onStop() must set the flag, and the synthesis callback must stop sending audio and call the appropriate callback completion/error path without blocking TalkBack. Test callback cancellation and service registration before distributing any APK.



## Model delivery and dual-voice feasibility — 2026-12-18

The official Sherpa-ONNX TTS model release was checked through its GitHub release metadata. Both selected Nepali archives are currently published and have these exact compressed sizes:

- Chitwan medium: `vits-piper-ne_NP-chitwan-medium.tar.bz2`, 67,213,467 bytes (about 64.1 MiB).
- Google medium: `vits-piper-ne_NP-google-medium.tar.bz2`, 80,242,801 bytes (about 76.5 MiB).
- Combined download: 147,456,268 bytes (about 140.6 MiB), before temporary extraction/storage overhead.

The underlying official Piper voice manifest lists the Chitwan ONNX model at 63,221,984 bytes and the Google ONNX model at 76,786,611 bytes. Google has 18 speaker IDs (0–17); Chitwan has one speaker. PiperHub labels Chitwan as male and Google as female, but explicitly estimates gender from sample pitch. These are useful voice choices, not verified speaker identities. Both model pages state the MIT license.

Implementation consequence: do not put both models inside the APK. Provide an accessible first-run model installer that downloads and verifies one archive at a time, extracts only the required ONNX model and `tokens.txt` into app-private storage, and retains enough free space for temporary archive/extraction files. The app must report the required download/storage size before starting and allow retry after interruption. Speech generation must use only local files after installation.

## File-backed inference API and runtime configuration — 2026-12-18

The current Sherpa Kotlin API source confirms:
- `OfflineTts(assetManager = null, config = ...)` initializes from file paths via the native `newFromFile` path.
- `OfflineTtsVitsModelConfig` accepts explicit `model`, `tokens`, and `dataDir` paths.
- `OfflineTts` exposes `sampleRate()`, `numSpeakers()`, `lang()`, `generateWithConfigAndCallback()`, and `free()/release()`.
- `GenerationConfig` supports speaker ID, speed, and pre-phonemized `phonemeCodepoints`.
- Sherpa's own engine uses Piper phonemization when `usePhonemize` is enabled; the custom service should initialize Piper phonemization once, verify the model's returned language, and keep each model's `OfflineTts` instance and speaker selection separate.

The model-specific Sherpa sample uses VITS model and token paths under a model directory and reports a 22,050 Hz sample rate for these Nepali medium models. The custom file-backed configuration should use absolute app-private paths and be validated by loading each model and generating a short Nepali test utterance before marking installation complete.

## Download archive caution

A July 2026 upstream issue reported that direct Hugging Face paths for some converted Piper models, including Chitwan, were not reliably accessible to automated downloaders (HTTP 401). The official Sherpa-ONNX release archives are currently listed and have measurable sizes, so use the Sherpa release archive URLs as the primary distribution source. Still, the installer must handle HTTP errors, interrupted downloads, insufficient storage, corrupt archives, and checksum/file-presence validation. Do not mark a model installed merely because the HTTP download completed.

## Current implementation status after this review

This is still a design and source-validation checkpoint. No system TTS service, installer, or dual-model voice manager has been committed yet. The next code milestone is to integrate a complete file-backed Sherpa engine with a cancellation-safe Android `TextToSpeechService`, then run CI and inspect the manifest/DEX/native libraries. Device-level TalkBack and audio tests remain mandatory before the APK is offered as ready.


## First Android system-service implementation committed — 2026-12-18

A first implementation slice has now been added to the V2 branch:

- `NepaliTtsService.kt` extends Android `TextToSpeechService`, registers the Nepali language, exposes Chitwan and Google voice names, loads the selected local model, performs Piper phonemization, and streams Sherpa-generated PCM16 audio through Android's synthesis callback.
- Request cancellation uses an `AtomicBoolean` owned by the active synthesis request. `onStop()` sets that flag; the Sherpa generation callback checks it before and during every audio buffer and returns 0 to stop generation. The service also checks the Boolean result of `audioAvailable()`.
- `NepaliTtsEngine.kt` provides file-backed VITS model loading from app-private `filesDir/voices/<voice>`, keeps separate native model instances for Chitwan and Google, and exposes Google speaker IDs 0–17.
- `res/xml/tts_engine.xml` and the app manifest now register the Android TTS service and engine configuration action.
- `CheckVoiceData.kt` and the manifest's `CHECK_TTS_DATA` activity report which of the two voice models are installed.

Commits in this implementation slice:
- `faf11e0` — file-backed Sherpa engine manager.
- `f4179be` — cancellation-aware Android TextToSpeechService.
- `6c0ffdf` — TTS engine metadata.
- `591374a` — manifest service and configuration registration.
- `328e823` — voice-data integrity activity.
- `f73ec9c` — register voice-data check activity.

Important limitations: this is an initial source integration, not a release-ready app. The model downloader/extractor and accessible voice-selection UI are not implemented yet. The current launcher Activity still contains the old external-eSpeak diagnostic path. No CI build has yet been observed for these commits, so Kotlin/Gradle compatibility is unverified. In particular, the Android service callback lifecycle, Piper phonemizer initialization, file-backed model inference, and cancellation behavior still require compilation and device tests. Do not distribute this APK as ready.


## Model installer and app controls added — 2026-12-18

The next implementation slice adds:

- `NepaliModelInstaller.kt`: downloads the official Chitwan or Google Sherpa-ONNX archive over HTTPS, checks the expected archive length, extracts only the matching ONNX model, its JSON metadata, and `tokens.txt`, verifies the ONNX file size and MD5 from the upstream Piper voice manifest, and installs into app-private `filesDir/voices/<voice>`.
- The installer checks available internal storage before starting. It installs one model at a time and skips re-downloading a model that passes the local integrity check.
- Apache Commons Compress 1.27.1 is added for BZip2/TAR archive extraction.
- The launcher UI now has separate TalkBack-labeled controls to install Chitwan and Google voices and select the preferred voice. The app's preview TTS client now targets this app's own engine package instead of the separately installed eSpeak engine.
- The engine preview selects the requested voice name instead of always choosing the first Nepali voice.

The installer and UI are source-level implementation only until the current GitHub Actions build completes. The model archives are roughly 64.1 MiB (Chitwan) and 76.5 MiB (Google); extraction requires additional free storage, which is checked before download.

## CI compiler feedback and correction

The first build containing the new Android TTS service failed because the code treated `SynthesisCallback.audioAvailable()` as a Boolean. Android's API returns an integer status code. The service was corrected to compare the result with `TextToSpeech.SUCCESS` and cancel generation on any non-success result. Later commits also improve checksum formatting and API 23 compatibility.

The current V2 branch includes these implementation commits:
- `0919afc` model installer.
- `2cb86b5` archive extraction dependency.
- `2afb422` accessible install and voice-selection UI.
- `bf57c81` synthesis callback status correction.
- `fe9f8a9` checksum and Android API compatibility corrections.
- `325247d` selected voice handling.
- `5d1ec21` free-storage check.

As of this note, Actions runs for the newer commits are still queued/in progress. A successful compile and APK inspection have not yet been confirmed. Model inference and TalkBack cancellation still require real Galaxy A23 device testing. The APK must not be distributed as release-ready before those gates pass.


## Build 73 APK inspection and phonemizer correction — 2026-12-18

The custom V2 CI build (run 50273976266, commit 746ccc39eed2b9795b43059ac20a533eca2c7602) completed successfully. Its APK was downloaded and inspected:
- The custom NepaliTtsService and NepaliTtsEngine classes are present in DEX.
- Sherpa-ONNX JNI/runtime and Piper phonemizer native libraries are packaged for arm64-v8a, armeabi-v7a, and x86_64.
- Android TTS engine metadata is packaged.
- ONNX models are intentionally downloaded by the installer rather than bundled in the APK.
- This is package-structure validation only; actual model loading, speech, and TalkBack behavior remain untested on a physical phone.

A source review found the Nepali Piper model locale is ne_NP, while its model JSON specifies the eSpeak phonemizer voice key as ne. The engine was corrected to pass ne explicitly. The Android CHECK_TTS_DATA flow was also tightened to require the ONNX file, tokens, and model JSON metadata before reporting a voice as available.

Next gates: CI compile after these changes; verify archive extraction on-device; install and load both voices; listen to samples; test TalkBack cancellation and focus on Galaxy A23.


## Latest source and CI review — 2026-12-18 (Builds 78–81)

- Build #78 succeeded after requiring the ONNX model, tokens, and JSON metadata to all be present before a voice is reported as installed.
- Build #79 succeeded after changing the Google 18-speaker model label to a neutral multi-speaker label. Speaker gender labels still require listening verification.
- Build #79 APK was downloaded for structural inspection. It contains the TTS metadata resource, DEX classes, and Sherpa-ONNX/Piper native libraries for arm64-v8a, armeabi-v7a, and x86_64. APK size is approximately 129 MB. This remains structural validation only.
- Installer replacement now stages the new model and preserves the prior installed model as a backup until the replacement passes file/checksum validation.
- Synthesis callback chunk sizes are now rounded down to an even byte count so PCM16 audio is not split between the two bytes of a sample.
- Builds #80 and #81 were triggered for these latest changes and are still running at the time of this note.

Remaining release blockers:
1. CI success does not prove the downloaded model initializes in the native runtime or produces audible Nepali speech.
2. Verify model archive extraction, JSON sidecar paths, and phonemizer initialization on a real ARM64 Android device.
3. Verify TalkBack can interrupt speech and regain focus promptly; the companion app's preview Stop button is not by itself proof that TalkBack's system-engine cancellation works.
4. Test Chitwan and Google speaker samples before presenting confirmed male/female labels.
5. Test install, offline synthesis, long text, language switching, audio cancellation, and memory/battery use on the user's Samsung Galaxy A23.

Do not publish the current APK as release-ready until these device-level gates pass.
