#!/usr/bin/env python3
"""Convert a pinned Piper config.json phoneme_id_map into Sherpa tokens.txt.

This intentionally handles only the documented single-ID-per-symbol Piper map.
It does not modify ONNX metadata or claim that a model graph is Sherpa-compatible.
"""
from __future__ import annotations

import argparse
import json
from pathlib import Path
from typing import Any


def render_tokens(config: dict[str, Any]) -> str:
    id_map = config.get("phoneme_id_map")
    if not isinstance(id_map, dict) or not id_map:
        raise ValueError("config must contain a non-empty phoneme_id_map object")

    num_symbols = config.get("num_symbols")
    if not isinstance(num_symbols, int) or isinstance(num_symbols, bool) or num_symbols <= 0:
        raise ValueError("config must contain a positive integer num_symbols")

    entries: list[tuple[int, str]] = []
    seen_ids: dict[int, str] = {}
    for symbol, raw_ids in id_map.items():
        if not isinstance(symbol, str) or not symbol or any(ch.isspace() for ch in symbol):
            raise ValueError(f"invalid token symbol: {symbol!r}")
        if not isinstance(raw_ids, list) or len(raw_ids) != 1:
            raise ValueError(f"token {symbol!r} must map to exactly one integer ID")
        token_id = raw_ids[0]
        if not isinstance(token_id, int) or isinstance(token_id, bool):
            raise ValueError(f"token {symbol!r} has a non-integer ID")
        if token_id < 0 or token_id >= num_symbols:
            raise ValueError(
                f"token {symbol!r} ID {token_id} is outside [0, {num_symbols})"
            )
        previous = seen_ids.get(token_id)
        if previous is not None:
            raise ValueError(
                f"duplicate token ID {token_id}: {previous!r} and {symbol!r}"
            )
        seen_ids[token_id] = symbol
        entries.append((token_id, symbol))

    entries.sort()
    return "".join(f"{symbol} {token_id}\n" for token_id, symbol in entries)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("config", type=Path, help="pinned Piper config.json")
    parser.add_argument("output", type=Path, help="destination tokens.txt")
    parser.add_argument("--expect-entries", type=int)
    parser.add_argument("--expect-num-symbols", type=int)
    parser.add_argument("--expect-max-id", type=int)
    args = parser.parse_args()

    config = json.loads(args.config.read_text(encoding="utf-8"))
    content = render_tokens(config)
    ids = [int(line.rsplit(" ", 1)[1]) for line in content.splitlines()]
    if args.expect_entries is not None and len(ids) != args.expect_entries:
        raise SystemExit(f"expected {args.expect_entries} tokens, got {len(ids)}")
    if args.expect_num_symbols is not None and config["num_symbols"] != args.expect_num_symbols:
        raise SystemExit(
            f"expected num_symbols={args.expect_num_symbols}, got {config['num_symbols']}"
        )
    if args.expect_max_id is not None and max(ids) != args.expect_max_id:
        raise SystemExit(f"expected max token ID {args.expect_max_id}, got {max(ids)}")
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(content, encoding="utf-8", newline="\n")
    print(f"Wrote {len(content.splitlines())} token entries to {args.output}")


if __name__ == "__main__":
    main()
