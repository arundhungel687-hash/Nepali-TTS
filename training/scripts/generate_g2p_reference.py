#!/usr/bin/env python3
"""Generate temporary Kotlin parity fixtures from a pinned upstream G2P checkout.

The upstream lexicon is downloaded only into the CI runner. Neither it nor the
generated pronunciation fixtures are committed or packaged in the APK.
"""
from __future__ import annotations

import argparse
import csv
import sys
from pathlib import Path

WORDS = [
    "चार", "छ", "आज", "मान्छे", "चीन", "सञ्चार",
    "वर्ष", "विकास", "विश्वास", "प्रभाव", "विश्वविद्यालय",
    "शिक्षा", "शक्ति", "शासन", "संस्कृति", "सुलोचना",
    "नेपालले", "संविधान", "अगाडि", "काठमाडौं", "घरमा",
    "अंग", "अंक", "अँग", "आमाबाबु", "मुग्लिन",
    "विद्यालय", "राष्ट्र", "प्रविधि", "दृष्टिविहीन",
]


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--frontend-root", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()

    root = args.frontend_root.resolve()
    sys.path.insert(0, str(root))
    from real_nepali.g2p import phonemize_word

    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("w", encoding="utf-8", newline="") as stream:
        writer = csv.writer(stream, delimiter="\\t", lineterminator="\\n")
        writer.writerow(["text", "source", "phones"])
        for word in WORDS:
            result = phonemize_word(word, profile="real_nepali_v0.2")
            writer.writerow([word, result.source, " ".join(result.phones)])

    lexicon = root / "data" / "frontend" / "candidates_lexicon.tsv"
    if not lexicon.is_file():
        raise SystemExit(f"Pinned upstream lexicon not found: {lexicon}")
    print(f"Generated {len(WORDS)} pinned G2P reference rows: {args.output}")
    print(f"Verified upstream lexicon is present: {lexicon}")


if __name__ == "__main__":
    main()
