#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
javac -encoding UTF-8 -d "$tmp" \
  app/src/main/java/com/zhangshuo/magicnotice/ui/model/behavior/ConditionalSpeech.java \
  tools/checks/ConditionalSpeechCheck.java
java -cp "$tmp" ConditionalSpeechCheck
