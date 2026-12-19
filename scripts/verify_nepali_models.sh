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
  local expected_bytes="$4"
  local expected_sha256="$5"
  local dir="$WORK_DIR/$name"
  mkdir -p "$dir"

  echo "Checking $name" | tee -a "$REPORT"
  curl --fail --location --retry 3 --retry-delay 2 "$archive" -o "$dir/model.tar.bz2"

  local actual_bytes
  actual_bytes="$(stat -c '%s' "$dir/model.tar.bz2")"
  if [[ "$actual_bytes" != "$expected_bytes" ]]; then
    echo "ERROR: archive size mismatch for $name (expected $expected_bytes, got $actual_bytes)" | tee -a "$REPORT"
    exit 1
  fi

  if ! printf '%s  %s\n' "$expected_sha256" "$dir/model.tar.bz2" | sha256sum --check --status; then
    echo "ERROR: SHA-256 mismatch for $name" | tee -a "$REPORT"
    exit 1
  fi
  echo "Archive size: $actual_bytes bytes (verified)" | tee -a "$REPORT"
  echo "Archive SHA-256: verified" | tee -a "$REPORT"

  tar -xjf "$dir/model.tar.bz2" -C "$dir"

  local onnx
  onnx="$(find "$dir" -type f -name "$expected_onnx" -print -quit)"
  local tokens
  tokens="$(find "$dir" -type f -name tokens.txt -print -quit)"
  local metadata
  metadata="$(find "$dir" -type f -name "${expected_onnx}.json" -print -quit)"

  if [[ -z "$onnx" || ! -s "$onnx" ]]; then
    echo "ERROR: missing or empty ONNX model: $expected_onnx" | tee -a "$REPORT"
    exit 1
  fi
  if [[ -z "$tokens" || ! -s "$tokens" ]]; then
    echo "ERROR: missing or empty tokens.txt" | tee -a "$REPORT"
    exit 1
  fi
  if [[ -z "$metadata" || ! -s "$metadata" ]]; then
    echo "ERROR: missing or empty model metadata: ${expected_onnx}.json" | tee -a "$REPORT"
    exit 1
  fi

  echo "ONNX: $expected_onnx ($(du -h "$onnx" | cut -f1))" | tee -a "$REPORT"
  echo "Tokens: present" | tee -a "$REPORT"
  echo "Metadata: present" | tee -a "$REPORT"
  echo "Archive: $archive" | tee -a "$REPORT"
  echo "" | tee -a "$REPORT"
}

verify_model \
  "chitwan" \
  "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-ne_NP-chitwan-medium.tar.bz2" \
  "ne_NP-chitwan-medium.onnx" \
  "67213467" \
  "65fa157c090844bbe5b38c1c3e4321535f569fdbb526c08aaa2ad22c09d51279"

verify_model \
  "google-medium" \
  "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/vits-piper-ne_NP-google-medium.tar.bz2" \
  "ne_NP-google-medium.onnx" \
  "80242801" \
  "73c1e093451867779ec2b55cc3666de2db058019a2e7760e8c8f294a42caca2a"

echo "Both Nepali model archives passed checksum, size, and required-file checks." | tee -a "$REPORT"
echo "Starting real CPU inference for both models..." | tee -a "$REPORT"
python scripts/smoke_test_nepali_tts.py "$WORK_DIR" 2>&1 | tee -a "$REPORT"
echo "PASS: checksum, archive structure, phonemization, and real CPU inference for both models." | tee -a "$REPORT"
