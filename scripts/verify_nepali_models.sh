#!/usr/bin/env bash
set -euo pipefail

WORK_DIR="${RUNNER_TEMP:-/tmp}/nepali-tts-model-check"
mkdir -p "$WORK_DIR"
REPORT="$WORK_DIR/model-verification.txt"
: > "$REPORT"

verify_model() {
  local name="$1"
  local archive="$2"
  local expected_onnx="$3"
  local dir="$WORK_DIR/$name"
  mkdir -p "$dir"

  echo "Checking $name" | tee -a "$REPORT"
  curl --fail --location --retry 3 --retry-delay 2 "$archive" -o "$dir/model.tar.bz2"
  tar -xjf "$dir/model.tar.bz2" -C "$dir"

  local onnx
  onnx="$(find "$dir" -type f -name "$expected_onnx" -print -quit)"
  local tokens
  tokens="$(find "$dir" -type f -name tokens.txt -print -quit)"

  if [[ -z "$onnx" || ! -s "$onnx" ]]; then
    echo "ERROR: missing or empty ONNX model: $expected_onnx" | tee -a "$REPORT"
    exit 1
  fi
  if [[ -z "$tokens" || ! -s "$tokens" ]]; then
    echo "ERROR: missing or empty tokens.txt" | tee -a "$REPORT"
    exit 1
  fi

  echo "ONNX: $expected_onnx ($(du -h "$onnx" | cut -f1))" | tee -a "$REPORT"
  echo "Tokens: present" | tee -a "$REPORT"
  echo "Archive: $archive" | tee -a "$REPORT"
  echo "Result: files verified; runtime inference is NOT yet tested." | tee -a "$REPORT"
  echo "" | tee -a "$REPORT"
}

verify_model \
  "chitwan" \
  "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-ne_NP-chitwan-medium.tar.bz2" \
  "ne_NP-chitwan-medium.onnx"

verify_model \
  "google-medium" \
  "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-ne_NP-google-medium.tar.bz2" \
  "ne_NP-google-medium.onnx"

echo "Both Nepali model archives passed file-integrity checks." | tee -a "$REPORT"
