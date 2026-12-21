package com.zhangshuo.magicnotice.ui.model.behavior;

import com.zhangshuo.magicnotice.db.model.NotificationData;
import com.zhangshuo.magicnotice.tts.TTSHelper;
import com.zhangshuo.magicnotice.ui.model.BehaviorModel;

import java.util.ArrayList;
import java.util.List;

public class BroadcastBehaviorModel extends BehaviorModel {
    public static final int CONTENT_TYPE_APP = 0x0001;
    public static final int CONTENT_TYPE_TITLE = 0x0002;
    public static final int CONTENT_TYPE_TXT = 0x0004;
    private boolean notice;
    private String languageName = "";
    private float speed = 1f;//如果值为 1，则速率不会变化。 如果值为 0.5，则速率会减慢一半。 如果值为 3，则速率为三倍
    private float voice = 100;// 0.0 到 100.0
    private int volume = 100;
    private int contentType = CONTENT_TYPE_APP | CONTENT_TYPE_TITLE | CONTENT_TYPE_TXT;
    private String prefix;
    private String suffix;
    private boolean autoPlay = true;
    // Missing from 1.8.5 rules: false preserves their original fields and prefix/suffix.
    private Boolean conditionalSpeech;
    private List<ConditionalSpeech.Rule> speechRules;
    private String speechFallback;
    // Absent in both published 1.8.5 and the first private conditional build.
    private String speechMode;
    private String speechText;
    private String speechPattern;
    private Boolean speechPatternTitle;
    // null indicates an older rule whose behavior must be preserved until edited.
    private Boolean speechAdvancedEnabled;

    public boolean opensAdvancedSpeech() {
        if (speechAdvancedEnabled != null) return speechAdvancedEnabled;
        return isConditionalSpeech() || (speechRules != null && !speechRules.isEmpty())
                || ConditionalSpeech.TEXT.equals(speechMode) || ConditionalSpeech.REGEX.equals(speechMode)
                || ConditionalSpeech.SILENT.equals(speechMode);
    }

    public int getSpeechFields() {
        if (speechAdvancedEnabled == null && !ConditionalSpeech.LEGACY.equals(speechMode)) {
            return CONTENT_TYPE_TITLE | CONTENT_TYPE_TXT;
        }
        return contentType & 7;
    }

    public void setSpeechTab(boolean advanced, int fields) {
        speechAdvancedEnabled = advanced;
        contentType = fields & 7;
    }

    public String getSpeechMode() { return speechMode; }
    public void setSpeechMode(String value) { speechMode = value; }
    public String getSpeechText() { return ConditionalSpeech.clean(speechText); }
    public void setSpeechText(String value) { speechText = ConditionalSpeech.clean(value); }
    public String getSpeechPattern() { return speechPattern == null ? "" : speechPattern; }
    public void setSpeechPattern(String value) { speechPattern = value; }
    public boolean isSpeechPatternTitle() { return Boolean.TRUE.equals(speechPatternTitle); }
    public void setSpeechPatternTitle(boolean value) { speechPatternTitle = value; }

    public void initComposerDraft(boolean existing) {
        if (speechMode != null) return;
        if (!existing) {
            speechMode = ConditionalSpeech.FULL;
            speechAdvancedEnabled = false;
        } else if (isConditionalSpeech()) {
            // Before the composer, the conditional mode ignored the legacy affixes.
            prefix = null;
            suffix = null;
            speechText = getSpeechFallback();
            speechMode = speechText.isEmpty() ? ConditionalSpeech.SILENT : ConditionalSpeech.TEXT;
        } else {
            speechMode = ConditionalSpeech.LEGACY;
        }
    }

    public String renderSpeech(String app, String title, String body) {
        if (speechMode == null) {
            return isConditionalSpeech() ? resolveSpeech(title, body).text
                    : ConditionalSpeech.legacy(contentType, prefix, suffix, app, title, body);
        }

        if (Boolean.FALSE.equals(speechAdvancedEnabled)) {
            int fields = getSpeechFields();
            String selected = ConditionalSpeech.join("，",
                    (fields & CONTENT_TYPE_APP) != 0 ? app : null,
                    (fields & CONTENT_TYPE_TITLE) != 0 ? title : null,
                    (fields & CONTENT_TYPE_TXT) != 0 ? body : null);
            if (ConditionalSpeech.LEGACY.equals(speechMode)) {
                return ConditionalSpeech.legacy(contentType, prefix, suffix, app, title, body);
            }
            if (fields == 0) return "";
            return selected.isEmpty() ? "" : ConditionalSpeech.join("，", prefix, selected, suffix);
        }

        ConditionalSpeech.Result matched = ConditionalSpeech.render(speechRules, "", title, body);
        if (matched.matchedIndex >= 0) return matched.text.isEmpty()
                ? "" : ConditionalSpeech.join("，", prefix, matched.text, suffix);
        String message;
        switch (speechMode) {
            case ConditionalSpeech.LEGACY:
                return ConditionalSpeech.legacy(contentType, prefix, suffix, app, title, body);
            case ConditionalSpeech.FULL:
                message = ConditionalSpeech.join("，", title, body);
                break;
            case ConditionalSpeech.TEXT:
                message = getSpeechText();
                break;
            case ConditionalSpeech.REGEX:
                message = ConditionalSpeech.extract(getSpeechPattern(), getSpeechText(),
                        isSpeechPatternTitle() ? title : body);
                break;
            default:
                return "";
        }
        return message.isEmpty() ? "" : ConditionalSpeech.join("，", prefix, message, suffix);
    }

    public boolean isConditionalSpeech() { return Boolean.TRUE.equals(conditionalSpeech); }
    public void setConditionalSpeech(boolean enabled) { conditionalSpeech = enabled ? Boolean.TRUE : null; }

    public List<ConditionalSpeech.Rule> getSpeechRules() {
        if (speechRules == null) speechRules = new ArrayList<>();
        return speechRules;
    }

    public String getSpeechFallback() { return ConditionalSpeech.clean(speechFallback); }
    public void setSpeechFallback(String fallback) { speechFallback = ConditionalSpeech.clean(fallback).isEmpty() ? null : fallback; }

    public ConditionalSpeech.Result resolveSpeech(String title, String body) {
        return ConditionalSpeech.render(speechRules, speechFallback, title, body);
    }


    public BroadcastBehaviorModel() {
        super(BehaviorType.BEHAVIOR_BROADCAST);
    }

    public static BroadcastBehaviorModel getDefault() {
        BroadcastBehaviorModel broadcastBehaviorModel = new BroadcastBehaviorModel();
        broadcastBehaviorModel.notice = true;
        broadcastBehaviorModel.speed = 1f;
        broadcastBehaviorModel.voice = 100;
        broadcastBehaviorModel.volume = 100;
        broadcastBehaviorModel.contentType = CONTENT_TYPE_TITLE | CONTENT_TYPE_TXT;
        broadcastBehaviorModel.prefix = null;
        broadcastBehaviorModel.suffix = null;
        broadcastBehaviorModel.autoPlay = true;
        return broadcastBehaviorModel;
    }

    public boolean isNotice() {
        return notice;
    }

    public void setNotice(boolean notice) {
        this.notice = notice;
    }

    public boolean isAutoPlay() {
        return autoPlay;
    }

    public void setAutoPlay(boolean autoPlay) {
        this.autoPlay = autoPlay;
    }

    public String getLanguageName() {
        return languageName;
    }

    public void setLanguageName(String languageName) {
        this.languageName = languageName;
    }

    public float getSpeed() {
        return speed;
    }

    public void setSpeed(float speed) {
        this.speed = speed;
    }

    public int getVolume() {
        return volume;
    }

    public void setVolume(int volume) {
        this.volume = volume;
    }

    public int getVoice() {
        int tmpVoice = Math.round(voice);
        tmpVoice = Math.max(0, tmpVoice);
        tmpVoice = Math.min(tmpVoice, 100);
        return tmpVoice;
    }

    public void setVoice(float voice) {
        this.voice = voice;
    }

    public boolean hasContentType(int contentType) {
        return (this.contentType & contentType) == contentType;
    }

    public int getContentType() {
        return contentType;
    }

    public void setContentType(int contentType) {
        this.contentType = contentType;
    }

    public String getPrefix() {
        return prefix;
    }

    public void setPrefix(String prefix) {
        this.prefix = prefix;
    }

    public String getSuffix() {
        return suffix;
    }

    public void setSuffix(String suffix) {
        this.suffix = suffix;
    }

    @Override
    public void exec(NotificationData notificationData) {
        super.exec(notificationData);
        TTSHelper.getInstance().addTTSInfo(notificationData, this);
    }
}
