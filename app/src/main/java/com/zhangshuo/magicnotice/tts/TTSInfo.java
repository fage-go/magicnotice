package com.zhangshuo.magicnotice.tts;

import androidx.annotation.Keep;

import com.zhangshuo.magicnotice.db.model.NotificationData;
import com.zhangshuo.magicnotice.ui.model.behavior.BroadcastBehaviorModel;
import com.zhangshuo.magicnotice.ui.model.behavior.ConditionalSpeech;

@Keep
public class TTSInfo {
    private NotificationData notificationData;
    private BroadcastBehaviorModel behaviorModel;

    public TTSInfo() {
    }

    public TTSInfo(NotificationData notificationData, BroadcastBehaviorModel behaviorModel) {
        this.notificationData = notificationData;
        this.behaviorModel = behaviorModel;
    }

    public NotificationData getNotificationData() {
        return notificationData;
    }

    public void setNotificationData(NotificationData notificationData) {
        this.notificationData = notificationData;
    }

    public BroadcastBehaviorModel getBehaviorModel() {
        return behaviorModel;
    }

    public void setBehaviorModel(BroadcastBehaviorModel behaviorModel) {
        this.behaviorModel = behaviorModel;
    }

    public String getSpeech() {
        if (behaviorModel.isConditionalSpeech()) {
            return behaviorModel.resolveSpeech(notificationData.getTitle(), notificationData.getContent()).text;
        }
        return ConditionalSpeech.legacy(behaviorModel.getContentType(), behaviorModel.getPrefix(),
                behaviorModel.getSuffix(), notificationData.getAppName(), notificationData.getTitle(),
                notificationData.getContent());
    }
}
