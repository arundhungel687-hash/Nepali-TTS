# Kala Nepali VITS Candidate — Android Integration Audit

Date: 2026-12-23
Branch: `nepali-voice-quality-v2`

## Candidate

- Model: `ampixa/real-nepali-v0.2-kala`
- Model card: https://huggingface.co/ampixa/real-nepali-v0.2-kala
- Artifact: `real_nepali_v02_kala.fp32.onnx` (listed as 77.7 MB in the repository file browser; model card rounds the download to ~60 MB)
- Runtime format: FP32 ONNX, fused VITS encoder/decoder, 22,050 Hz.
- Inputs documented by the model card: `input` (int64 phone IDs), `input_lengths`, `scales`, `sid`.
- Model card lists 6 speaker slots and a separate speaker map:
  - algenib=0
  - barsha=1
  - kala=2
  - slr143_F=3
  - slr43_0546=4
  - slr43_2099=5
- Public speaker table lists five speakers and says the synthetic algenib training data was excluded from the v0.2 public release. The map and graph speaker count still include slot 0; resolve this apparent metadata mismatch before exposing it in the app.
- The model card recommends `kala` (sid 2) for demo/production and `barsha` (sid 1) as second-best human voice. The published card does not specify speaker gender; do not label any voice male/female without reliable evidence.

## Compatibility assessment

This candidate is materially closer to the current app than the previously investigated Matcha end-to-end graph: it is a VITS ONNX model and its release instructions explicitly show direct Piper CLI inference. The current Android app already uses Sherpa-ONNX OfflineTts VITS, so a separate loader experiment may be feasible.

It is **not yet proven drop-in compatible**:
- The app currently generates input phonemes with Piper's eSpeak-based `piperPhonemizeText(..., "ne")`.
- Kala was trained with Ampixa's custom `real_nepali` G2P and its own 48-phone inventory plus gemination and lexicon/rule handling.
- The app's current Piper phonemizer cannot be assumed to emit Kala's exact phone sequence or token IDs.
- The model card's Piper CLI example is useful evidence of the model family, but Android Sherpa compatibility still needs graph/config/tokens validation.

## Sherpa-ONNX v2.0.4 graph-input gate (verified from source)

The pinned Sherpa-ONNX v2.0.4 implementation in `sherpa-onnx/csrc/offline-tts-vits-model.cc` was inspected:
- Its Piper/Coqui VITS path constructs `input`, `input_lengths`, and `scales`, then conditionally supplies `sid` only when input name 4 is exactly `sid`, and `langid` only when input name 5 is exactly `langid`.
- It does not construct or pass a `prosody_features` tensor.
- Ampixa's training guide documents that its custom simple exporter can emit `input, input_lengths, scales, sid[, prosody_features]` when the model has multiple speakers / nonzero prosody dimension.

Therefore, if the released Kala ONNX graph actually has a required `prosody_features` input, the standard Sherpa-ONNX v2.0.4 Piper VITS path cannot satisfy that graph input contract as-is. A successful token-map conversion or model metadata inspection does not establish runtime compatibility. The actual released ONNX graph's input names, element types, ranks and required dimensions must be inspected before deciding whether to use Sherpa, patch the model graph, or use a separate ONNX Runtime inference path. Do not attempt production integration by merely renaming files or adding Piper metadata.

## Voice-quality evidence and limitations

- The model card recommends Kala for production/demo and Barsha second.
- Kala's training set is documented as 200 utterances / 0.37 hours; the card explicitly warns that long-sentence prosody can be flat.
- Barsha has 808 rows / 1.62 hours; the card says its recording conditions vary.
- No gender labels or native-speaker listening evidence for this app's target device are established by this audit.
- The published RTF is a laptop CPU figure, not an Android Galaxy A23 benchmark.

## Licensing

The model card declares CC-BY-SA-4.0 for model weights and code; the listed OpenSLR corpus components are also CC-BY-SA-4.0, while the Google lexicon seed is CC-BY-4.0. Any redistribution in this app must preserve attribution and comply with the share-alike terms. This is a release gate, not a reason to silently bundle the model.

## Required proof-of-concept gates

1. Pin a model revision and download the ONNX, config, tokens and speaker map; record exact SHA-256 hashes and sizes.
2. Inspect ONNX graph names, types, ranks, opset and external tensor data.
3. Compare the config/token inventory against Sherpa's VITS loader and run a minimal Android CPU inference in an isolated test harness.
4. Port/reproduce the exact Kala G2P frontend and normalization; compare phones against upstream golden fixtures. Do not route the production engine to this model until this is exact.
5. Resolve the six-slot / five-public-speaker metadata discrepancy and obtain trustworthy voice presentation labels.
6. Measure startup, synthesis latency, peak memory, thermal/battery impact and APK download size on an ARM64 Galaxy A23.
7. Listen to a fixed Nepali benchmark with at least kala and barsha, then test TalkBack speech, interruption, navigation and service restarts.
8. Keep Chitwan male and Google Nepali female available as fallbacks. Do not publish an APK as an audio-quality upgrade until all gates pass.

## Decision

**Promising candidate for the next isolated Android VITS proof of concept; not approved for production integration or APK release yet.** It may offer a smaller and more app-compatible path than Matcha, but the custom G2P, speaker metadata, possible extra graph input, quality limitations and CC-BY-SA obligations must be handled first.
