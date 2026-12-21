#!/usr/bin/env python3
"""Generate sample WAV files for several Seto Bagh speaker IDs."""
import pathlib
import sherpa_onnx
import soundfile as sf

root = pathlib.Path("seto-bagh")
config = sherpa_onnx.OfflineTtsConfig(
    model=sherpa_onnx.OfflineTtsModelConfig(
        vits=sherpa_onnx.OfflineTtsVitsModelConfig(
            model=str(root / "ne-seto_bagh-medium.onnx"),
            tokens=str(root / "tokens.txt"),
            data_dir=str(root / "espeak-ng-data"),
        ),
        num_threads=2,
        provider="cpu",
    )
)
tts = sherpa_onnx.OfflineTts(config)
text = "नमस्कार। मेरो नाम नेपाली हो। आज मौसम राम्रो छ। नेपाल हाम्रो सुन्दर देश हो।"
for sid in range(18):
    # Exercise the same raw-text path used by the Android service. The model's
    # embedded eSpeak metadata and data_dir perform Nepali phonemization.
    audio = tts.generate(text=text, sid=sid, speed=1.0)
    if not audio.samples or audio.sample_rate != 22050:
        raise RuntimeError(f"Speaker {sid} returned invalid audio")
    output = root / f"speaker-{sid:02d}.wav"
    sf.write(str(output), audio.samples, audio.sample_rate)
    print(f"Speaker {sid}: {len(audio.samples) / audio.sample_rate:.2f}s -> {output}")
