package com.zhangshuo.magicnotice.util;

import java.util.Calendar;
import java.util.TimeZone;

public final class HomeCleanupCutoff {
    private HomeCleanupCutoff() {}

    /** Convert the chosen local date to the inclusive limit used by the existing DAO. */
    public static long beforeLocalDate(long picked, TimeZone timeZone) {
        Calendar day = Calendar.getInstance(timeZone);
        day.setTimeInMillis(picked);
        day.set(Calendar.HOUR_OF_DAY, 0);
        day.set(Calendar.MINUTE, 0);
        day.set(Calendar.SECOND, 0);
        day.set(Calendar.MILLISECOND, 0);
        long start = day.getTimeInMillis();
        int offsetChange = timeZone.getOffset(start - 12 * 60 * 60 * 1000L) - timeZone.getOffset(start);
        if (offsetChange > 0) {
            // A few zones repeat midnight when clocks fall back. Calendar can pick the later one.
            Calendar earlier = Calendar.getInstance(timeZone);
            earlier.setTimeInMillis(start - offsetChange);
            if (earlier.get(Calendar.YEAR) == day.get(Calendar.YEAR)
                    && earlier.get(Calendar.DAY_OF_YEAR) == day.get(Calendar.DAY_OF_YEAR)
                    && earlier.get(Calendar.HOUR_OF_DAY) == 0 && earlier.get(Calendar.MINUTE) == 0
                    && earlier.get(Calendar.SECOND) == 0 && earlier.get(Calendar.MILLISECOND) == 0) {
                start = earlier.getTimeInMillis();
            }
        }
        return start - 1;
    }
}
