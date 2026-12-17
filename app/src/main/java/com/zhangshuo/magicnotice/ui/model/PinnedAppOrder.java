package com.zhangshuo.magicnotice.ui.model;

import com.zhangshuo.magicnotice.db.model.NotificationApp;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Global preference; only applications from the current notification group are rendered. */
public final class PinnedAppOrder {
    private PinnedAppOrder() {}

    public static List<String> decode(String stored) {
        Set<String> packages = new LinkedHashSet<>();
        for (String entry : stored.split(",")) {
            if (!entry.isEmpty()) packages.add(entry);
        }
        return new ArrayList<>(packages);
    }

    public static List<String> toggle(List<String> current, String packageName) {
        List<String> next = new ArrayList<>(current);
        if (!next.remove(packageName)) next.add(0, packageName);
        return next;
    }

    public static final class Groups {
        public final List<NotificationApp> pinned = new ArrayList<>();
        public final List<NotificationApp> other = new ArrayList<>();
    }

    public static Groups group(List<NotificationApp> rows, List<String> pinnedPackages) {
        Map<String, NotificationApp> remaining = new LinkedHashMap<>();
        for (NotificationApp row : rows) {
            if (row.packageName != null && !row.packageName.isEmpty()) {
                remaining.put(row.packageName, row);
            }
        }
        Groups groups = new Groups();
        for (String key : pinnedPackages) {
            NotificationApp row = remaining.remove(key);
            if (row != null) groups.pinned.add(row);
        }
        groups.other.addAll(remaining.values());
        return groups;
    }
}
