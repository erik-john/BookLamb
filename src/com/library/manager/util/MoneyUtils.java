package com.library.manager.util;

import java.math.BigDecimal;

/** Exact decimal formatting and conversion; money is stored in integer minor units. */
public final class MoneyUtils {
    private MoneyUtils() {}

    public static String decimal(long minorUnits) {
        return BigDecimal.valueOf(minorUnits, 2).toPlainString();
    }

    public static String symbol(String currency) {
        return "USD".equals(currency) ? "$" : "¥";
    }

    public static String format(long minorUnits, String currency) {
        return symbol(currency) + decimal(minorUnits);
    }

    /** Exact display, including legacy values whose product exceeds long range. */
    public static String formatTotal(int quantity, long unitPrice, String currency) {
        return symbol(currency) + BigDecimal.valueOf(unitPrice, 2)
                .multiply(BigDecimal.valueOf(quantity)).toPlainString();
    }

    /** Caller validates permitted input syntax and sign. */
    public static long parseMinorUnits(String value) {
        return new BigDecimal(value).movePointRight(2).longValueExact();
    }

    public static long parseRate(String value) {
        String text = value.trim();
        if (!text.matches("[0-9]+(\\.[0-9]{1,6})?")) {
            throw new IllegalArgumentException();
        }
        long scaled = new BigDecimal(text).movePointRight(6).longValueExact();
        if (scaled <= 0) {
            throw new IllegalArgumentException();
        }
        return scaled;
    }

    public static String formatRate(long scaled) {
        return BigDecimal.valueOf(scaled, 6).stripTrailingZeros().toPlainString();
    }
}
