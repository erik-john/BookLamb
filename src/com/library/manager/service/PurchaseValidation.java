package com.library.manager.service;
import com.library.manager.util.MoneyUtils;
import com.library.manager.util.DateUtils;


/** Shared input and arithmetic checks, independent of Android. */
public final class PurchaseValidation {
    private PurchaseValidation() {}

    public enum Reason {
        DATE_RANGE, SUPPLIER, TITLE, QUANTITY, PRICE, CURRENCY,
        AMOUNT_OVERFLOW, MERGE_QUANTITY, DUPLICATE, LOCKED,
        BELOW_SOLD, NOT_EDITABLE
    }

    public static final class Failure extends IllegalArgumentException {
        public final Reason reason;
        public Failure(Reason reason) {
            super(reason.name());
            this.reason = reason;
        }
    }

    public static void require(boolean valid, Reason reason) {
        if (!valid) throw new Failure(reason);
    }

    public static int quantity(String text) {
        String value = text.trim();
        require(value.matches("[0-9]+"), Reason.QUANTITY);
        try {
            int n = Integer.parseInt(value);
            require(n > 0, Reason.QUANTITY);
            return n;
        } catch (NumberFormatException e) {
            throw new Failure(Reason.QUANTITY);
        }
    }

    /** Positive monetary amount in integer minor units, at most two decimal places. */
    public static long price(String text) {
        String value = text.trim();
        require(value.matches("(?:[0-9]+(?:\\.[0-9]{0,2})?|\\.[0-9]{1,2})"), Reason.PRICE);
        try {
            long p = MoneyUtils.parseMinorUnits(value);
            require(p > 0, Reason.PRICE);
            return p;
        } catch (ArithmeticException e) {
            throw new Failure(Reason.PRICE);
        }
    }

    public static long total(int quantity, long price) {
        require(quantity > 0, Reason.QUANTITY);
        require(price > 0, Reason.PRICE);
        require(price <= Long.MAX_VALUE / quantity, Reason.AMOUNT_OVERFLOW);
        return price * quantity;
    }

    public static int mergedQuantity(long existing, int additional, long price) {
        require(additional > 0, Reason.QUANTITY);
        require(existing >= 0 && existing <= (long) Integer.MAX_VALUE - additional,
                Reason.MERGE_QUANTITY);
        int merged = (int) (existing + additional);
        total(merged, price);
        return merged;
    }

    public static void dateRange(String from, String to) {
        require(DateUtils.isOrderedRange(from, to), Reason.DATE_RANGE);
    }

    public static boolean containsHan(String value) {
        for (int i = 0; i < value.length();) {
            int cp = value.codePointAt(i);
            if ((cp >= 0x3400 && cp <= 0x4DBF) || (cp >= 0x4E00 && cp <= 0x9FFF)
                    || (cp >= 0xF900 && cp <= 0xFAFF)
                    || (cp >= 0x20000 && cp <= 0x2FA1F)
                    || (cp >= 0x30000 && cp <= 0x323AF)) return true;
            i += Character.charCount(cp);
        }
        return false;
    }
}
