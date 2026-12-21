#!/usr/bin/env python3
"""Generate sample WAV files for several Seto Bagh speaker IDs."""
import pathlib
import sherpa_onnx
import soundfile as sf
from piper_phonemize import phonemize_espeak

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
phoneme_sentences = phonemize_espeak(text, "ne")
if not phoneme_sentences or not any(phoneme_sentences):
    raise RuntimeError("eSpeak did not produce Nepali phonemes")
token_sentences = [[symbol for symbol in sentence] for sentence in phoneme_sentences]
for sid in range(18):
    # Seto Bagh uses a Piper token vocabulary, so pass the phoneme symbols
    # exactly as Kotlin GenerationConfig.tokens does in the Android service.
    generation = sherpa_onnx.GenerationConfig()
    generation.sid = sid
    generation.speed = 1.0
    generation.tokens = token_sentences
    audio = tts.generate("", generation)
    if not audio.samples or audio.sample_rate != 22050:
        raise RuntimeError(f"Speaker {sid} returned invalid audio")
    output = root / f"speaker-{sid:02d}.wav"
    sf.write(str(output), audio.samples, audio.sample_rate)
    print(f"Speaker {sid}: {len(audio.samples) / audio.sample_rate:.2f}s -> {output}")
