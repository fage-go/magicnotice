package com.zhangshuo.magicnotice.db.model;

/** Highest matching row at preview time, so no newly arrived row can be deleted. */
public class HomeCleanupPreview {
    public long matchingCount;
    public long lastMatchingId;
}
