package com.library.manager.util;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** ISO calendar dates in the phone's local time zone. */
public final class DateUtils {
    private DateUtils() {}

    public static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    /** The month parameter is zero-based, as used by Android DatePicker. */
    public static String fromDatePicker(int year, int month, int day) {
        return String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day);
    }

    public static boolean isOrderedRange(String from, String to) {
        return from != null && to != null && from.compareTo(to) <= 0;
    }
}
