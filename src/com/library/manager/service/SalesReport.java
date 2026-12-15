package com.library.manager.service;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeMap;

/** Financial reporting in the selling currency, using each sale's immutable cost and rate. */
public final class SalesReport {
    private static final BigInteger ZERO = BigInteger.ZERO;
    private static final BigDecimal RATE_SCALE = BigDecimal.valueOf(1000000L);

    public static BigInteger originalCost(BigInteger quantity, long unitCost) {
        return quantity.multiply(BigInteger.valueOf(unitCost));
    }

    /** Round the total converted cost, not each book, to the nearest minor unit. */
    public static BigInteger convertedCost(BigInteger quantity, long unitCost,
            String purchaseCurrency, String saleCurrency, Long rateScaled) {
        BigInteger nativeCost = originalCost(quantity, unitCost);
        if (purchaseCurrency.equals(saleCurrency)) return nativeCost;
        if (rateScaled == null || rateScaled.longValue() <= 0)
            throw new IllegalStateException("Missing historical exchange rate");
        BigDecimal cost = new BigDecimal(nativeCost);
        BigDecimal rate = BigDecimal.valueOf(rateScaled.longValue());
        if ("USD".equals(purchaseCurrency) && "RMB".equals(saleCurrency))
            return cost.multiply(rate).divide(RATE_SCALE, 0, RoundingMode.HALF_UP).toBigIntegerExact();
        if ("RMB".equals(purchaseCurrency) && "USD".equals(saleCurrency))
            return cost.multiply(RATE_SCALE).divide(rate, 0, RoundingMode.HALF_UP).toBigIntegerExact();
        throw new IllegalArgumentException("Unsupported currency");
    }

    public static String margin(BigInteger profit, BigInteger revenue) {
        if (revenue.signum() <= 0) return "—";
        return new BigDecimal(profit).movePointRight(2)
                .divide(new BigDecimal(revenue), 2, RoundingMode.HALF_UP).toPlainString() + "%";
    }

    public static final class Money {
        public BigInteger revenue = ZERO, cost = ZERO;
        public BigInteger profit() { return revenue.subtract(cost); }
        public String margin() { return SalesReport.margin(profit(), revenue); }
        private void add(BigInteger amount, BigInteger purchaseCost) {
            revenue = revenue.add(amount);
            cost = cost.add(purchaseCost);
        }
    }

    public static final class Totals {
        public BigInteger transactions = ZERO, books = ZERO;
        public final Money usd = new Money(), rmb = new Money();
        public Money money(String currency) {
            if ("USD".equals(currency)) return usd;
            if ("RMB".equals(currency)) return rmb;
            throw new IllegalArgumentException("Unsupported currency");
        }
        private void add(boolean sale, BigInteger quantity, String currency,
                BigInteger revenue, BigInteger cost) {
            if (sale) transactions = transactions.add(BigInteger.ONE);
            books = books.add(quantity);
            money(currency).add(revenue, cost);
        }
    }

    public static final class Day {
        public final String date;
        public final Totals totals = new Totals();
        private Day(String date) { this.date = date; }
    }

    public final Totals totals = new Totals();
    private final TreeMap<String, Day> days = new TreeMap<String, Day>(Collections.reverseOrder());
    private final String from, to;
    private long lastId;
    private boolean started;
    private String lastDate;
    private BigInteger runningQuantity = ZERO, runningCost = ZERO;

    public SalesReport(String from, String to) {
        if (from == null || to == null || from.compareTo(to) > 0)
            throw new IllegalArgumentException("Invalid report period");
        this.from = from;
        this.to = to;
    }

    /** Events must arrive in sale ID and event date order, including events before the period.
     * Cost deltas telescope to the rounded net cost, including partial returns/cancellations.
     * Events on the same date may be in any order; their daily total is invariant.
     */
    public void addEvent(long id, String date, boolean originalSale, long quantityDelta,
            long revenueDelta, long unitCost, String purchaseCurrency, String saleCurrency,
            Long rateScaled) {
        if (started && (id < lastId || (id == lastId && date.compareTo(lastDate) < 0)))
            throw new IllegalArgumentException("Unordered report events");
        if (!started || id != lastId) {
            runningQuantity = ZERO;
            runningCost = ZERO;
        }
        started = true;
        lastId = id;
        lastDate = date;
        BigInteger quantity = BigInteger.valueOf(quantityDelta);
        runningQuantity = runningQuantity.add(quantity);
        BigInteger nextCost = convertedCost(runningQuantity, unitCost,
                purchaseCurrency, saleCurrency, rateScaled);
        BigInteger costDelta = nextCost.subtract(runningCost);
        runningCost = nextCost;
        if (date.compareTo(from) < 0 || date.compareTo(to) > 0) return;
        BigInteger revenue = BigInteger.valueOf(revenueDelta);
        Day day = days.get(date);
        if (day == null) { day = new Day(date); days.put(date, day); }
        totals.add(originalSale, quantity, saleCurrency, revenue, costDelta);
        day.totals.add(originalSale, quantity, saleCurrency, revenue, costDelta);
    }

    public List<Day> daily() { return new ArrayList<Day>(days.values()); }
}
