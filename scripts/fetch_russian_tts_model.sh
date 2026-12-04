#!/usr/bin/env bash
set -euo pipefail

MODEL="vits-piper-ru_RU-denis-medium"
ROOT="$MODEL"
ASSET_DIR="app/src/main/assets/models/tts/$MODEL"
WORK_DIR="/tmp/headphone-jarvis-russian-tts"
ARCHIVE="${TTS_ARCHIVE:-$WORK_DIR/$MODEL.tar.bz2}"
REVISION="cf910fb59f1d79ab3b625a63993a108751c6c25d"
BASE="https://huggingface.co/rhasspy/piper-voices/resolve/$REVISION/ru/ru_RU/denis/medium"

mkdir -p "$WORK_DIR" "$ASSET_DIR"
if [[ ! -s "$ARCHIVE" ]]; then
  mkdir -p "$(dirname "$ARCHIVE")"
  curl --fail --location --retry 3 --retry-delay 2 \
    "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/$MODEL.tar.bz2" \
    -o "$ARCHIVE"
fi

test "$(stat -c '%s' "$ARCHIVE")" = "67190991"
echo "efa4c18e0b5e32b81d1b6df36b9d312831e5d545200e27848ef926a4cd930300  $ARCHIVE" | sha256sum --check -
bzip2 -t "$ARCHIVE"
tar -xjf "$ARCHIVE" -C "$WORK_DIR" --no-same-owner --no-same-permissions "$ROOT/tokens.txt"
cp "$WORK_DIR/$ROOT/tokens.txt" "$ASSET_DIR/tokens.txt"
test "$(stat -c '%s' "$ASSET_DIR/tokens.txt")" = "907"
test "$(md5sum "$ASSET_DIR/tokens.txt" | cut -d ' ' -f1)" = "$(md5sum "$WORK_DIR/$ROOT/tokens.txt" | cut -d ' ' -f1)"

curl --fail --location --retry 3 --retry-delay 2 "$BASE/ru_RU-denis-medium.onnx" -o "$ASSET_DIR/ru_RU-denis-medium.onnx"
curl --fail --location --retry 3 --retry-delay 2 "$BASE/MODEL_CARD" -o "$ASSET_DIR/MODEL_CARD"

test "$(stat -c '%s' "$ASSET_DIR/ru_RU-denis-medium.onnx")" = "63221984"
echo "0fdddcfaf23c01e9804bab8004e7d725  $ASSET_DIR/ru_RU-denis-medium.onnx" | md5sum --check -
test "$(stat -c '%s' "$ASSET_DIR/MODEL_CARD")" = "418"
echo "73e83feade9efaf4a342c62c0d84cae0  $ASSET_DIR/MODEL_CARD" | md5sum --check -
grep -qi "rdh base model" "$ASSET_DIR/MODEL_CARD"
grep -qi "CC0" "$ASSET_DIR/MODEL_CARD"

echo "Bundled Russian Piper TTS assets:"
du -h "$ASSET_DIR"/*
