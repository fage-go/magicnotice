package com.zhangshuo.magicnotice.db.model;

/** Application represented in a notification category, with its current unread count. */
public class NotificationApp {
    public String packageName;
    public String appName;
    public String logoPath;
    public int unreadCount;
}
