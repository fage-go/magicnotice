#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
base=app/src/main/java/com/zhangshuo/magicnotice
re2=""
if [[ "$#" -gt 0 ]]; then re2="$1"; else re2="$(find "$HOME/.gradle/caches/modules-2/files-2.1/com.google.re2j/re2j/1.8" -name 're2j-1.8.jar' -print -quit 2>/dev/null || true)"; fi
gson="$(find "$HOME/.gradle/caches/modules-2/files-2.1/com.google.code.gson/gson/2.8.5" -name 'gson-2.8.5.jar' -print -quit)"
[[ -f "$gson" && -f "$re2" ]]
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
s="$tmp/com/zhangshuo/magicnotice"
mkdir -p "$s/db/model" "$s/tts" "$s/ui/model"
echo 'package com.zhangshuo.magicnotice.db.model; public final class NotificationData {}' > "$s/db/model/NotificationData.java"
echo 'package com.zhangshuo.magicnotice.tts;
import com.zhangshuo.magicnotice.db.model.NotificationData;
import com.zhangshuo.magicnotice.ui.model.behavior.BroadcastBehaviorModel;
public final class TTSHelper { public static TTSHelper getInstance(){ return null; }
public void addTTSInfo(NotificationData n, BroadcastBehaviorModel m){} }' > "$s/tts/TTSHelper.java"
echo 'package com.zhangshuo.magicnotice.ui.model;
import com.zhangshuo.magicnotice.db.model.NotificationData;
public class BehaviorModel {
public static final class BehaviorType { public static int BEHAVIOR_BROADCAST=2003; }
public BehaviorModel(int type) {}
public void exec(NotificationData data){} }' > "$s/ui/model/BehaviorModel.java"
javac -encoding UTF-8 -cp "$gson:$re2" -d "$tmp" $(find "$s" -name '*.java') \
 "$base/ui/model/behavior/ConditionalSpeech.java" "$base/ui/model/behavior/BroadcastBehaviorModel.java" \
 tools/checks/ConditionalSpeechCheck.java tools/checks/InlineSpeechCheck.java
java -cp "$tmp:$gson:$re2" InlineSpeechCheck
java -cp "$tmp:$gson:$re2" ConditionalSpeechCheck
