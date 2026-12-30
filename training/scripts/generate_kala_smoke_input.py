#!/usr/bin/env python3
"""Create multi-sentence, multi-speaker Nepali token fixtures for Kala ONNX."""
from __future__ import annotations
import argparse
import json
import re
import sys
from pathlib import Path

PUNCTUATION = {
    ",": "<comma>", "،": "<comma>", "।": "<period>",
    ".": "<period>", "?": "<question>", "!": "<exclaim>",
}

def encode_text(text: str, frontend_root: Path, config: dict) -> dict:
    sys.path.insert(0, str(frontend_root.resolve()))
    from real_nepali.g2p import phonemize_text
    id_map = config["phoneme_id_map"]
    num_symbols = int(config["num_symbols"])

    def one(token: str) -> int:
        ids = id_map.get(token)
        if not isinstance(ids, list) or len(ids) != 1:
            raise ValueError(f"Expected one Kala ID for {token!r}, got {ids!r}")
        value = ids[0]
        if not isinstance(value, int) or not 0 <= value < num_symbols:
            raise ValueError(f"Out-of-range Kala ID for {token!r}: {value!r}")
        return value

    phones = []
    sources = []
    chunks = re.split(r"([,،।.!?])", text)
    for chunk in chunks:
        if not chunk:
            continue
        if chunk in PUNCTUATION:
            token = PUNCTUATION[chunk]
            # v0.4 has dedicated punctuation tokens. Keep compatibility with
            # v0.2 fixtures, whose vocabulary does not contain these tokens.
            if token in id_map:
                phones.append(token)
            continue
        words = phonemize_text(chunk, profile="real_nepali_v0.2")
        for word in words:
            phones.extend(phone for phone in word.phones if phone not in {".", "|"})
            sources.append(str(word.source))

    token_ids = [one("^")]
    for phone in phones:
        if phone in {"^", "$"}:
            raise ValueError(f"Unexpected reserved G2P token: {phone!r}")
        token_ids.append(one(phone))
    token_ids.append(one("$"))
    if len(token_ids) < 3:
        raise ValueError(f"G2P produced no encodable phones for {text!r}")
    return {"text": text, "words": sources, "phones": phones,
            "token_ids": token_ids, "num_symbols": num_symbols}

def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--frontend-root", type=Path, required=True)
    parser.add_argument("--config", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--texts", nargs="+", required=True)
    parser.add_argument("--speaker-ids", type=int, nargs="+", default=[1, 2])
    args = parser.parse_args()
    config = json.loads(args.config.read_text(encoding="utf-8"))
    fixtures = []
    for text in args.texts:
        if not text.strip():
            raise ValueError("Nepali test text must not be empty")
        encoded = encode_text(text, args.frontend_root, config)
        for speaker_id in args.speaker_ids:
            if not 0 <= speaker_id < int(config["num_speakers"]):
                raise ValueError(f"Invalid Kala speaker ID: {speaker_id}")
            fixtures.append({**encoded, "speaker_id": speaker_id})
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(fixtures, ensure_ascii=False, indent=2) + "\n",
                           encoding="utf-8")
    print(json.dumps(fixtures, ensure_ascii=False, indent=2))

if __name__ == "__main__":
    main()
