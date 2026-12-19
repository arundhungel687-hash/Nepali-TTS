# Nepali TTS

An offline Nepali Text-to-Speech Android app designed for blind and visually impaired users.

## Current features

- Android Text-to-Speech service integration for TalkBack and other Android apps.
- Two downloadable Nepali voice models: Chitwan (male) and Google-medium (18-speaker female-voice model, with gender estimated from sample pitch by the PiperHub catalog).
- Google-medium model supports 18 speaker IDs; the app can cycle through these variants. The PiperHub catalog classifies the model as female based on sample pitch, but this is an estimate rather than official per-speaker gender metadata.
- Offline synthesis after a voice model has been downloaded and verified.
- Accessible controls for writing text, speaking, stopping speech, installing voices, and checking TTS status.
- Voice model archives are checked with SHA-256 before installation.
- The app uses its own TTS engine for its in-app test and does not silently change the phone's default TTS engine.

## First-time setup

1. Install and open Nepali TTS.
2. Keep an internet connection available while downloading a voice model.
3. Choose **पुरुष आवाज स्थापना गर्नुहोस्** for the Chitwan model or **महिला आवाज स्थापना गर्नुहोस्** for the Google model.
4. Wait for the app to announce that installation has completed.
5. Enter Nepali text and choose **नेपालीमा पढ्नुहोस्** to test the voice. After installation, synthesis works offline.

The model downloads are large (approximately 67 MB for Chitwan and 80 MB for Google-medium, before extraction). Keep sufficient free storage and use a reliable connection.

## Using it with TalkBack

The app's own test screen can be used without changing the phone's current default TTS engine. To use Nepali TTS as the system speech engine, open Android **Text-to-speech settings** and select **नेपाली TTS** as the preferred engine. This is a manual choice; the app does not replace the current engine automatically. Keep the existing working engine selected until you are ready to test the new engine.

## Verification status

Automated CI checks verify that the APK contains the registered Android TTS service and required ARM64 runtime libraries. A separate CPU inference test verifies that the Chitwan model and all 18 Google-medium speaker IDs generate non-empty Nepali audio at 22,050 Hz.

These automated checks do not replace testing on a physical Android phone. Actual TalkBack behavior, perceived voice gender and quality, pronunciation, and performance still need device testing.

## Developer

App Develop by: arun dhungel
