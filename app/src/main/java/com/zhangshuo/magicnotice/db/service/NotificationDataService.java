package com.zhangshuo.magicnotice.db.service;

import android.os.SystemClock;
import android.text.TextUtils;

import androidx.lifecycle.LiveData;

import com.blankj.utilcode.util.AppUtils;
import com.blankj.utilcode.util.FileUtils;
import com.zhangshuo.common.util.AsyncCallUtils;
import com.zhangshuo.common.util.AsyncCallback;
import com.zhangshuo.common.util.FileUtil;
import com.zhangshuo.common.util.LocalDataUtil;
import com.zhangshuo.common.util.LogUtils;
import com.zhangshuo.common.util.StringUtil;
import com.zhangshuo.magicnotice.config.LocalDataKeys;
import com.zhangshuo.magicnotice.db.AppDatabase;
import com.zhangshuo.magicnotice.db.model.ConfigRuleData;
import com.zhangshuo.magicnotice.db.dao.NotificationDataDao;
import com.zhangshuo.magicnotice.db.model.CountInfo;
import com.zhangshuo.magicnotice.db.model.HomeCleanupPreview;
import com.zhangshuo.magicnotice.db.model.NotificationData;
import com.zhangshuo.magicnotice.db.model.NotificationApp;
import com.zhangshuo.magicnotice.notice.model.NotificationInfo;
import com.zhangshuo.magicnotice.ui.model.ConfigRuleModel;
import com.zhangshuo.magicnotice.ui.model.TabInfo;
import com.zhangshuo.magicnotice.util.TimeUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;

public class NotificationDataService {
    // Avoid removing a cached file between notification insertion's cache lookup and row insert.
    private static final Object NOTIFICATION_MEDIA_LOCK = new Object();
    private static final int MEDIA_REFERENCE_BATCH_SIZE = 256;


    public static void findNotificationById(int id, AsyncCallback<NotificationData> callback) {
        AsyncCallUtils.asyncCall(new Callable<NotificationData>() {
            @Override
            public NotificationData call() throws Exception {
                return AppDatabase.getInstance()
                        .notificationDataDao()
                        .findData(id);
            }
        }, callback);
    }

    public static void queryNotificationCount(AsyncCallback<CountInfo> callback) {
        AsyncCallUtils.asyncCall(new Callable<CountInfo>() {
            @Override
            public CountInfo call() throws Exception {
                Long count = AppDatabase.getInstance()
                        .notificationDataDao()
                        .queryCount();
                Long appCount = AppDatabase.getInstance()
                        .notificationDataDao()
                        .queryAppCount();
                return new CountInfo(count, appCount);
            }
        }, callback);
    }


    public static void queryNotReadCount(List<TabInfo> tabInfoList, AsyncCallback<List<TabInfo>> callback) {
        AsyncCallUtils.asyncCall(new Callable<List<TabInfo>>() {
            @Override
            public List<TabInfo> call() throws Exception {
                for (int i = 0; i < tabInfoList.size(); i++) {
                    TabInfo tabInfo = tabInfoList.get(i);
                    List<Integer> rules = tabInfo.getRelationIdList();
                    List<String> packages = tabInfo.getRelationPkgList();
                    tabInfo.setNotReadCount(AppDatabase.getInstance().notificationDataDao().countUnread(
                            tabInfo.getId(), categoryStartDay(tabInfo), rules.size(), rules, packages.size(), packages));
                }
                return tabInfoList;
            }
        }, callback);
    }

    public static void updateNotificationLock(int id, int lock, AsyncCallback<Boolean> callback) {
        AsyncCallUtils.asyncCall(new Callable<Boolean>() {
            @Override
            public Boolean call() throws Exception {
                AppDatabase.getInstance().notificationDataDao()
                        .updateLock(id, lock);
                return true;
            }
        }, callback);
    }

    public static void insertNotificationInfo(NotificationInfo notificationInfo, ConfigRuleModel configRuleModel, AsyncCallback<NotificationData> callback) {
        final long enqueued = SystemClock.elapsedRealtime();
        AsyncCallUtils.asyncSingleCall(new Callable<NotificationData>() {
            @Override
            public NotificationData call() throws Exception {
                final long started = SystemClock.elapsedRealtime();
                LogUtils.i("delivery phase=write_started queue_ms=" + (started - enqueued));
                NotificationData notificationData = new NotificationData();
                notificationData.setNoticeId(notificationInfo.getId());
                notificationData.setKey(notificationInfo.getKey());
                notificationData.setPackageName(notificationInfo.getPackageName());
                notificationData.setPostTime(notificationInfo.getPostTime());
                notificationData.setTitle(notificationInfo.getTitle());
                notificationData.setContent(notificationInfo.getContent());
                notificationData.setReadType(0);//0为未读
                if (configRuleModel != null) {
                    notificationData.setLock(configRuleModel.isCollect() ? 1 : 0);
                    notificationData.setRuleId(configRuleModel.getId());
                    notificationData.setRuleName(configRuleModel.getRuleName());
                }
                //获取appName
                notificationData.setAppName(AppUtils.getAppName(notificationInfo.getPackageName()));
                synchronized (NOTIFICATION_MEDIA_LOCK) {
                    //获取icon
                    String logoPath = cacheImage(() -> FileUtil.saveLogoToCache(notificationData.getPackageName()));
                    String iconPath = cacheImage(() -> FileUtil.saveIconToCache(notificationInfo.getIcon(),
                            notificationInfo.getIconColor(), notificationData.getPackageName(), notificationData.getKey()));
                    String picturePath = cacheImage(() -> FileUtil.saveBitmapToCache(
                            notificationInfo.getPictureBitmap(), null, notificationData.getKey()));
                    notificationData.setLogoPath(logoPath);
                    notificationData.setIconPath(iconPath);
                    notificationData.setPicturePath(picturePath);
                    Long id = AppDatabase.getInstance().notificationDataDao()
                            .insert(notificationData);
                    notificationData.setId(Math.toIntExact(id));
                }
                LogUtils.i("delivery phase=write_done work_ms=" + (SystemClock.elapsedRealtime() - started));
                return notificationData;
            }
        }, callback);
    }


    private static String cacheImage(Callable<String> write) {
        try {
            String path = write.call();
            if (path != null && !path.isEmpty()) {
                java.io.File cached = new java.io.File(path);
                if (cached.isFile() && cached.length() > 0) return path;
            }
        } catch (Exception e) {
            LogUtils.w("delivery phase=media_cache_failed error=" + e.getClass().getSimpleName());
        }
        return "";
    }

    public static long categoryStartDay(TabInfo tab) {
        if (tab.getId() < 0 || tab.getRelationDateOffset() < 0) return -1;
        Calendar start = Calendar.getInstance();
        start.setTime(TimeUtil.getTodayYMD());
        start.add(Calendar.DAY_OF_MONTH, -tab.getRelationDateOffset());
        return start.getTimeInMillis();
    }

    public static LiveData<List<NotificationApp>> observeCategoryApps(TabInfo tab, long startDay) {
        List<Integer> rules = tab.getRelationIdList();
        List<String> packages = tab.getRelationPkgList();
        return AppDatabase.getInstance().notificationDataDao().observeApps(tab.getId(), startDay,
                rules.size(), rules, packages.size(), packages);
    }

    public static void findCategoryMessages(TabInfo tab, long startDay, String selected, long cursor,
                                            boolean newer, int limit, AsyncCallback<List<NotificationData>> callback) {
        AsyncCallUtils.asyncCall(() -> {
            List<Integer> rules = tab.getRelationIdList();
            List<String> packages = tab.getRelationPkgList();
            if (newer) {
                List<NotificationData> rows = AppDatabase.getInstance().notificationDataDao().newerMessages(
                        tab.getId(), startDay, rules.size(), rules, packages.size(), packages, selected, cursor, limit);
                Collections.reverse(rows);
                return rows;
            }
            return AppDatabase.getInstance().notificationDataDao().olderMessages(
                    tab.getId(), startDay, rules.size(), rules, packages.size(), packages, selected, cursor, limit);
        }, callback);
    }

    public static void markRead(int id, AsyncCallback<Integer> callback) {
        AsyncCallUtils.asyncCall(() -> AppDatabase.getInstance().notificationDataDao().markRead(id), callback);
    }

    public static void findNotificationList(int ruleId, int page, int pageSize, AsyncCallback<List<NotificationData>> callback) {
        AsyncCallUtils.asyncCall(new Callable<List<NotificationData>>() {
            @Override
            public List<NotificationData> call() throws Exception {
                int start = (page - 1) * pageSize;
                return AppDatabase.getInstance().notificationDataDao()
                        .findDataByRuleList(ruleId, start, pageSize);
            }
        }, callback);
    }

    public static void findNotificationBySearch(String keyword, String packageName,
                                                int ruleId, long startDate, long endDate, int page, AsyncCallback<List<NotificationData>> callback) {
        AsyncCallUtils.asyncCall(new Callable<List<NotificationData>>() {
            @Override
            public List<NotificationData> call() throws Exception {
                long queryStartTime = 0;
                long queryEndTime = 0;
                if (startDate > 0) {
                    queryStartTime = TimeUtil.parseYMDTime(startDate);
                }
                if (endDate > 0) {
                    Calendar endCalendar = Calendar.getInstance(Locale.getDefault());
                    endCalendar.setTimeInMillis(TimeUtil.parseYMDTime(endDate));
                    endCalendar.add(Calendar.DAY_OF_MONTH, 1);
                    queryEndTime = endCalendar.getTimeInMillis();
                }
                String searchKey = "%%";
                if (!TextUtils.isEmpty(keyword)) {
                    searchKey = "%" + keyword + "%";
                }
                String searchPck = "";
                if (!TextUtils.isEmpty(packageName)) {
                    searchPck = packageName;
                }
                int start = (page - 1) * 20;
                return AppDatabase.getInstance().notificationDataDao()
                        .findDataWhereSearch(searchKey, searchPck, ruleId, queryStartTime, queryEndTime, start, 20);
            }
        }, callback);
    }

    public static void deleteById(int id, AsyncCallback<Boolean> callback) {
        AsyncCallUtils.asyncCall(new Callable<Boolean>() {
            @Override
            public Boolean call() throws Exception {
                AppDatabase.getInstance().notificationDataDao()
                        .deleteById(id);
                return true;
            }
        }, callback);
    }

    public static void deleteWithConditions(List<String> packageNameList,
                                            List<Integer> ruleIdList,
                                            long beforeTime, AsyncCallback<CountInfo> callback) {
        AsyncCallUtils.asyncCall(new Callable<CountInfo>() {
            @Override
            public CountInfo call() throws Exception {
                deleteNotification(packageNameList, ruleIdList, beforeTime);
                Long count = AppDatabase.getInstance()
                        .notificationDataDao()
                        .queryCount();
                Long appCount = AppDatabase.getInstance()
                        .notificationDataDao()
                        .queryAppCount();
                return new CountInfo(count, appCount);
            }
        }, callback);
    }

    public static void previewHomeCleanup(List<String> packages, List<Integer> rules, long cutoff,
                                          AsyncCallback<HomeCleanupPreview> callback) {
        AsyncCallUtils.asyncCall(() -> AppDatabase.getInstance().notificationDataDao()
                .previewHomeCleanup(packages.size(), packages, rules.size(), rules, cutoff), callback);
    }

    public static void confirmHomeCleanup(List<String> packages, List<Integer> rules, long cutoff,
                                         HomeCleanupPreview preview, AsyncCallback<Boolean> callback) {
        AsyncCallUtils.asyncCall(() -> {
            synchronized (NOTIFICATION_MEDIA_LOCK) {
                AppDatabase db = AppDatabase.getInstance();
                NotificationDataDao dao = db.notificationDataDao();
                Set<String> unreferenced = db.runInTransaction((Callable<Set<String>>) () -> {
                    List<NotificationData> rows = dao.findHomeCleanupRows(
                            packages.size(), packages, rules.size(), rules, cutoff, preview.lastMatchingId);
                    if (rows.size() != preview.matchingCount) return null;
                    dao.deleteHomeCleanupRows(packages.size(), packages, rules.size(), rules, cutoff,
                            preview.lastMatchingId);
                    Set<String> pending = new HashSet<>();
                    for (NotificationData row : rows) {
                        if (!TextUtils.isEmpty(row.getIconPath())) pending.add(row.getIconPath());
                        if (!TextUtils.isEmpty(row.getPicturePath())) pending.add(row.getPicturePath());
                    }
                    List<String> candidates = new ArrayList<>(pending);
                    for (int i = 0; i < candidates.size(); i += MEDIA_REFERENCE_BATCH_SIZE) {
                        int end = Math.min(i + MEDIA_REFERENCE_BATCH_SIZE, candidates.size());
                        pending.removeAll(dao.findReferencedHomeCleanupMedia(candidates.subList(i, end)));
                    }
                    return pending;
                });
                if (unreferenced == null) return false;
                // The transaction is committed before touching the filesystem.
                for (String path : unreferenced) FileUtils.delete(path);
                return true;
            }
        }, callback);
    }

    public static void deleteWithAutoClean(AsyncCallback<Boolean> callback) {
        AsyncCallUtils.asyncCall(new Callable<Boolean>() {
            @Override
            public Boolean call() throws Exception {
                try {
                    //先获取所有的配置
                    List<ConfigRuleData> dataList = AppDatabase.getInstance().configRuleDataDao().findDataList();
                    if (dataList.size() > 0) {
                        for (int i = 0; i < dataList.size(); i++) {
                            ConfigRuleData configRuleData = dataList.get(i);
                            String cleanTime = configRuleData.getCleanTime();
                            int cleanTimeInt = StringUtil.stringToInt(cleanTime);
                            if (cleanTimeInt == 0) continue;
                            Calendar calendar = Calendar.getInstance(Locale.getDefault());
                            calendar.add(Calendar.DATE, -cleanTimeInt);
                            deleteNotification(new ArrayList<>(), new ArrayList<>(Arrays.asList(configRuleData.getId())), calendar.getTimeInMillis());
                        }
                    }
                    //处理未命中规则的通知删除情况
                    String noHitCleanTimeStr = LocalDataUtil.get().getData(LocalDataKeys.SKEY_NO_HIT_CLEAN_TIME, "0");
                    int noHitCleanTime = StringUtil.stringToInt(noHitCleanTimeStr);
                    if (noHitCleanTime > 0) {
                        Calendar calendar = Calendar.getInstance(Locale.getDefault());
                        calendar.add(Calendar.DATE, -noHitCleanTime);
                        deleteNotification(new ArrayList<>(), new ArrayList<>(Arrays.asList(0)), calendar.getTimeInMillis());
                    }
                    return true;
                } catch (Exception e) {
                    e.printStackTrace();
                    return false;
                }
            }
        }, callback);
    }

    private static void deleteNotification(List<String> packageNameList,
                                           List<Integer> ruleIdList,
                                           long beforeTime) {

        List<NotificationData> notificationDataList = AppDatabase.getInstance().notificationDataDao().findDataByConditions(
                packageNameList.size(), packageNameList, ruleIdList.size(), ruleIdList, beforeTime
        );
        AppDatabase.getInstance().notificationDataDao()
                .deleteByConditions(packageNameList.size(), packageNameList, ruleIdList.size(), ruleIdList, beforeTime);

        for (int i = 0; i < notificationDataList.size(); i++) {
            NotificationData notificationData = notificationDataList.get(i);
            String iconPath = notificationData.getIconPath();
            String picturePath = notificationData.getPicturePath();
            FileUtils.delete(iconPath);
            FileUtils.delete(picturePath);
        }
    }

}
