package com.library.manager.service;

import com.library.manager.util.DateUtils;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;

/** Shared inclusive date and currency filters for history and reports. */
public final class SalesHistoryFilter {
    public static final int DAILY = 0, MONTHLY = 1, RANGE = 2;
    public static final int ALL = 0, USD_USD = 1, RMB_RMB = 2, MERGED = 3;
    public final String from, to, search;
    public final int currency;

    public SalesHistoryFilter(String from, String to, String search, int currency) {
        if (!DateUtils.isOrderedRange(from, to)) throw new IllegalArgumentException("Invalid date range");
        if (currency < ALL || currency > MERGED) throw new IllegalArgumentException("Invalid currency filter");
        this.from = from;
        this.to = to;
        this.search = search == null ? "" : search.trim();
        this.currency = currency;
    }

    public static String monthStart(int year, int month) {
        return DateUtils.fromDatePicker(year, month, 1);
    }

    public static String monthEnd(int year, int month) {
        Calendar c = new GregorianCalendar(year, month, 1);
        return DateUtils.fromDatePicker(year, month, c.getActualMaximum(Calendar.DAY_OF_MONTH));
    }

    public String whereClause() {
        return " WHERE h.sale_date>=? AND h.sale_date<=?" + commonWhere();
    }

    /** Reports need preceding events to reconcile rounded cost deltas. */
    public String reportWhereClause() {
        return " WHERE h.event_date<=?" + commonWhere();
    }

    private String commonWhere() {
        String sql = "";
        if (search.length() > 0) sql += " AND (h.title LIKE ? ESCAPE '!' OR h.supplier_name LIKE ? ESCAPE '!')";
        if (currency == USD_USD || currency == RMB_RMB) sql += " AND h.purchase_currency=? AND h.currency=?";
        else if (currency == MERGED) sql += " AND h.purchase_currency<>h.currency";
        return sql;
    }

    public String[] arguments() {
        List<String> args = new ArrayList<String>();
        args.add(from);
        args.add(to);
        addCommonArguments(args);
        return args.toArray(new String[args.size()]);
    }

    public String[] reportArguments() {
        List<String> args = new ArrayList<String>();
        args.add(to);
        addCommonArguments(args);
        return args.toArray(new String[args.size()]);
    }

    private void addCommonArguments(List<String> args) {
        if (search.length() > 0) {
            String pattern = "%" + search.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
            args.add(pattern);
            args.add(pattern);
        }
        if (currency == USD_USD || currency == RMB_RMB) {
            String code = currency == USD_USD ? "USD" : "RMB";
            args.add(code);
            args.add(code);
        }
    }
}
