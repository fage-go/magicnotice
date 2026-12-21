#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
javac -encoding UTF-8 -d "$tmp" \
  tools/checks/OneLineRuleParser.java \
  tools/checks/OneLineRuleParserCheck.java
java -cp "$tmp" com.zhangshuo.magicnotice.ui.rule.OneLineRuleParserCheck
