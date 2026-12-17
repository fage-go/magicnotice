import com.zhangshuo.magicnotice.db.model.NotificationApp;
import com.zhangshuo.magicnotice.ui.model.PinnedAppOrder;
import com.zhangshuo.magicnotice.util.HomeCleanupCutoff;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.TimeZone;
import java.util.stream.Collectors;

public class HomeChangesCheck {
    static void expect(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }

    static NotificationApp app(String packageName) {
        NotificationApp a = new NotificationApp();
        a.packageName = packageName;
        return a;
    }

    static List<String> names(List<NotificationApp> apps) {
        return apps.stream().map(a -> a.packageName).collect(Collectors.toList());
    }

    static void assertDay(String zone, LocalDate day) {
        ZoneId id = ZoneId.of(zone);
        long pickedAtNoon = day.atTime(12, 30).atZone(id).toInstant().toEpochMilli();
        long trueStart = day.atStartOfDay(id).toInstant().toEpochMilli();
        long cutoff = HomeCleanupCutoff.beforeLocalDate(pickedAtNoon, TimeZone.getTimeZone(zone));
        expect(cutoff + 1 == trueStart, zone + " " + day + " local boundary");
    }

    public static void main(String[] ignored) {
        List<String> pins = PinnedAppOrder.decode("app.b,app.a,app.b,,never.present");
        expect(pins.equals(Arrays.asList("app.b", "app.a", "never.present")), "decode order/de-dupe");
        List<NotificationApp> newest = Arrays.asList(app("app.a"), app("app.c"), app("app.b"), app(""));
        PinnedAppOrder.Groups groups = PinnedAppOrder.group(newest, pins);
        expect(names(groups.pinned).equals(Arrays.asList("app.b", "app.a")), "pin order");
        expect(names(groups.other).equals(Arrays.asList("app.c")), "normal order/no duplicates");
        List<String> unpinned = PinnedAppOrder.toggle(pins, "app.a");
        groups = PinnedAppOrder.group(newest, unpinned);
        expect(names(groups.other).equals(Arrays.asList("app.a", "app.c")), "unpin restores newest order");
        List<String> repinned = PinnedAppOrder.toggle(unpinned, "app.a");
        expect(repinned.get(0).equals("app.a"), "recent pin first");
        expect(PinnedAppOrder.decode(String.join(",", repinned)).equals(repinned), "restart persistence round trip");
        groups = PinnedAppOrder.group(Arrays.asList(app("app.c")), repinned);
        expect(groups.pinned.isEmpty(), "pins stay within the current group");
        expect(PinnedAppOrder.group(newest, repinned).pinned.size() == 2, "returning to group restores visible pins");

        assertDay("Asia/Shanghai", LocalDate.of(2026, 12, 17));
        assertDay("Pacific/Kiritimati", LocalDate.of(2027, 1, 1));
        assertDay("America/New_York", LocalDate.of(2026, 3, 8));
        assertDay("America/New_York", LocalDate.of(2026, 11, 1));
        assertDay("America/Santiago", LocalDate.of(2026, 9, 6));
        assertDay("America/Havana", LocalDate.of(2026, 11, 1));
        System.out.println("PASS: 8 pin-order checks and 6 cutoff checks");
    }
}
