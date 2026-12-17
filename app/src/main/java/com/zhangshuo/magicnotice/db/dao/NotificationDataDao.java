package com.zhangshuo.magicnotice.db.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.zhangshuo.magicnotice.db.model.HomeCleanupPreview;
import com.zhangshuo.magicnotice.db.model.NotificationApp;
import com.zhangshuo.magicnotice.db.model.NotificationData;

import java.util.List;


@Dao
public interface NotificationDataDao {

    @Insert
    Long insert(NotificationData notificationData);

    @Query("select count(id) from notificationdata")
    Long queryCount();

    @Query("select count(distinct packageName) from notificationdata")
    Long queryAppCount();

    @Query("select * from notificationdata where id=:id")
    NotificationData findData(int id);

    @Query("update notificationdata set readType=1 where id <:lastId")
    void updateReadType(int lastId);

    @Query("select * from notificationdata where ruleId in (:ruIds) order by id desc limit 1")
    NotificationData queryLastNotification(List<Integer> ruIds);

    String CATEGORY = " FROM notificationdata WHERE (:tabId != -1 OR lock = 1)"
            + " AND (:tabId IN (-2, -1) OR ((:startDay = -1 OR postTime >= :startDay)"
            + " AND (:ruleCount = 0 OR ruleId IN (:rules))"
            + " AND (:packageCount = 0 OR packageName IN (:packages))))";
    String APP_FILTER = CATEGORY + " AND (:selected IS NULL OR packageName = :selected)";

    // SQLite takes the name and icon from the row with the single MAX(id) in each group.
    @Query("SELECT packageName, appName, logoPath, SUM(CASE WHEN readType = 0 THEN 1 ELSE 0 END) AS unreadCount"
            + CATEGORY + " GROUP BY packageName ORDER BY MAX(id) DESC")
    LiveData<List<NotificationApp>> observeApps(int tabId, long startDay, int ruleCount, List<Integer> rules,
                                                int packageCount, List<String> packages);

    @Query("SELECT *" + APP_FILTER + " AND id < :before ORDER BY id DESC LIMIT :limit")
    List<NotificationData> olderMessages(int tabId, long startDay, int ruleCount, List<Integer> rules,
                                         int packageCount, List<String> packages, String selected, long before, int limit);

    @Query("SELECT *" + APP_FILTER + " AND id > :after ORDER BY id ASC LIMIT :limit")
    List<NotificationData> newerMessages(int tabId, long startDay, int ruleCount, List<Integer> rules,
                                         int packageCount, List<String> packages, String selected, long after, int limit);

    @Query("SELECT COUNT(*)" + CATEGORY + " AND readType = 0")
    int countUnread(int tabId, long startDay, int ruleCount, List<Integer> rules,
                    int packageCount, List<String> packages);

    @Query("UPDATE notificationdata SET readType = 1 WHERE id = :id AND readType = 0")
    int markRead(int id);

    @Query("select * from notificationdata where ruleId=:ruleId order by id desc limit :start,:pageSize ")
    List<NotificationData> findDataByRuleList(int ruleId, long start, int pageSize);

    @Query("select * from notificationdata  where" +
            " (:pkgSize=0 or packageName in (:pkgs))" +
            " and (:ruIdSize=0 or ruleId in (:ruIds))" +
            " and postTime<=:beforeTime" +
            " and lock=0")
    List<NotificationData> findDataByConditions(
            int pkgSize, List<String> pkgs,
            int ruIdSize, List<Integer> ruIds, long beforeTime);

    @Query("delete from notificationdata where " +
            " (:pkgSize=0 or packageName in (:pkgs))" +
            " and (:ruIdSize=0 or ruleId in (:ruIds))" +
            " and postTime<=:beforeTime" +
            " and lock=0")
    void deleteByConditions(int pkgSize,List<String> pkgs, int ruIdSize, List<Integer> ruIds, long beforeTime);

    String HOME_CLEANUP_FILTER = " FROM notificationdata WHERE (:pkgSize = 0 OR packageName IN (:pkgs))"
            + " AND (:ruleSize = 0 OR ruleId IN (:rules)) AND postTime <= :cutoff AND lock = 0";

    @Query("SELECT COUNT(*) AS matchingCount, COALESCE(MAX(id), 0) AS lastMatchingId"
            + HOME_CLEANUP_FILTER)
    HomeCleanupPreview previewHomeCleanup(int pkgSize, List<String> pkgs, int ruleSize,
                                         List<Integer> rules, long cutoff);

    @Query("SELECT *" + HOME_CLEANUP_FILTER + " AND id <= :lastId")
    List<NotificationData> findHomeCleanupRows(int pkgSize, List<String> pkgs, int ruleSize,
                                               List<Integer> rules, long cutoff, long lastId);

    @Query("DELETE" + HOME_CLEANUP_FILTER + " AND id <= :lastId")
    void deleteHomeCleanupRows(int pkgSize, List<String> pkgs, int ruleSize,
                               List<Integer> rules, long cutoff, long lastId);

    @Query("SELECT iconPath FROM notificationdata WHERE iconPath IN (:paths)"
            + " UNION SELECT picturePath FROM notificationdata WHERE picturePath IN (:paths)"
            + " UNION SELECT logoPath FROM notificationdata WHERE logoPath IN (:paths)")
    List<String> findReferencedHomeCleanupMedia(List<String> paths);

    @Query("delete from notificationdata where id=:id")
    void deleteById(int id);

    @Query("select * from notificationdata where (:packageName='' or packageName=:packageName) " +
            "and (:startDate=0 or postTime>=:startDate) " +
            "and (:endDate=0 or postTime<=:endDate) " +
            "and (:ruleId=-1 or ruleId=:ruleId) " +
            "and (title like :keyword or content like :keyword or appName like :keyword or ruleName like :keyword) " +
            "order by id desc limit :start,:pageSize")
    List<NotificationData> findDataWhereSearch(String keyword, String packageName, int ruleId, long startDate, long endDate, long start, int pageSize);

    @Query("update notificationdata set lock=:lock where id=:id")
    void updateLock(int id, int lock);
}
