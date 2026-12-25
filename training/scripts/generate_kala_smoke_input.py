#!/usr/bin/env python3
"""Create a test-only real Nepali token sequence for the pinned Kala ONNX graph."""
from __future__ import annotations
import argparse
import json
import sys
from pathlib import Path

def main() -> None:
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--frontend-root",type=Path,required=True)
    parser.add_argument("--config",type=Path,required=True)
    parser.add_argument("--output",type=Path,required=True)
    parser.add_argument("--word",default="चार")
    parser.add_argument("--speaker-id",type=int,default=2)
    args=parser.parse_args()
    sys.path.insert(0,str(args.frontend_root.resolve()))
    from real_nepali.g2p import phonemize_word
    config=json.loads(args.config.read_text(encoding="utf-8"))
    id_map=config["phoneme_id_map"]
    num_symbols=config["num_symbols"]
    result=phonemize_word(args.word,profile="real_nepali_v0.2")
    phones=result.phones
    def one(token: str) -> int:
        ids=id_map.get(token)
        if not isinstance(ids,list) or len(ids)!=1:
            raise SystemExit(f"Expected exactly one Kala ID for token {token!r}, got {ids!r}")
        value=ids[0]
        if not isinstance(value,int) or not 0 <= value < num_symbols:
            raise SystemExit(f"Invalid Kala token ID for {token!r}: {value!r}")
        return value
    token_ids=[one("^")]
    for phone in phones:
        if phone in {".","|"}:
            continue
        if phone in {"^","$"}:
            raise SystemExit(f"Unexpected reserved token from G2P: {phone}")
        token_ids.append(one(phone))
    token_ids.append(one("$"))
    if len(token_ids)<3:
        raise SystemExit("G2P produced no encodable phone tokens")
    args.output.parent.mkdir(parents=True,exist_ok=True)
    payload={"text":args.word,"source":result.source,"phones":phones,
             "token_ids":token_ids,"speaker_id":args.speaker_id,
             "num_symbols":num_symbols}
    args.output.write_text(json.dumps(payload,ensure_ascii=False,indent=2)+"\\n",encoding="utf-8")
    print(json.dumps(payload,ensure_ascii=False))

if __name__=="__main__":
    main()
