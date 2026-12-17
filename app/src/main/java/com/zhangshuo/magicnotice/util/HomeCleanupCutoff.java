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
        return day.getTimeInMillis() - 1;
    }
}
