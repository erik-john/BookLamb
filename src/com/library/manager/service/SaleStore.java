package com.library.manager.service;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.library.manager.db.DatabaseHelper;
import com.library.manager.util.DateUtils;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.math.BigInteger;

/** Inventory reads and atomic, batch-specific sale registration. */
public final class SaleStore {
    private final SQLiteDatabase db;
    private static final String STOCK = "SELECT v.purchase_id,v.book_id,v.supplier_id,v.title,"
            + "v.supplier_name,v.purchase_date,v.unit_price,v.currency,v.stock_quantity,v.net_sold";

    public enum Reason { STOCK, RATE_REQUIRED, CHANGED, DATE }
    public enum Sort { DATE, SUPPLIER }

    public static final class Failure extends IllegalArgumentException {
        public final Reason reason;
        public Failure(Reason reason) {
            super(reason.name());
            this.reason = reason;
        }
    }

    public static final class Batch {
        public final long id, bookId, supplierId, cost, stock, sold;
        private BigInteger revenueUsd = BigInteger.ZERO, revenueRmb = BigInteger.ZERO;

        public BigInteger revenueUsd() { return revenueUsd; }
        public BigInteger revenueRmb() { return revenueRmb; }
        public final String title, supplier, date, currency;

        private Batch(Cursor c) {
            id = c.getLong(0);
            bookId = c.getLong(1);
            supplierId = c.getLong(2);
            title = c.getString(3);
            supplier = c.getString(4);
            date = c.getString(5);
            cost = c.getLong(6);
            currency = c.getString(7);
            stock = c.getLong(8);
            sold = c.getLong(9);
        }

        private boolean samePurchase(Batch b) {
            return id == b.id && bookId == b.bookId && supplierId == b.supplierId
                    && cost == b.cost && currency.equals(b.currency) && date.equals(b.date);
        }
    }

    public static final class Rate {
        public final long id, scaled;
        private Rate(long id, long scaled) {
            this.id = id;
            this.scaled = scaled;
        }
    }

    public SaleStore(Context context) throws IOException {
        db = DatabaseHelper.get(context).getWritableDatabase();
    }

    public List<Batch> available() {
        return available("", Sort.DATE);
    }

    /** Literal substring search; compatible with Android 4.2.2 SQLite. */
    public List<Batch> available(String query, Sort sort) {
        return overview(query, sort, false);
    }

    /** One row per purchase batch; accumulate monetary amounts exactly in Java. */
    public List<Batch> overview(String query, Sort sort, boolean soldTab) {
        String term = query == null ? "" : query.trim();
        String sql = soldTab
                ? STOCK + ",s.currency,s.net_revenue FROM v_stock v JOIN v_sale_summary s"
                    + " ON s.purchase_id=v.purchase_id WHERE v.net_sold>0"
                : STOCK + " FROM v_stock v WHERE v.stock_quantity>0";
        String[] args = null;
        if (term.length() > 0) {
            String pattern = "%" + term.replace("!", "!!").replace("%", "!%")
                    .replace("_", "!_") + "%";
            sql += " AND (v.title LIKE ? ESCAPE '!' OR v.supplier_name LIKE ? ESCAPE '!')";
            args = new String[]{pattern, pattern};
        }
        // Use fixed SQL fragments, never user input in ORDER BY.
        if (sort == Sort.SUPPLIER) {
            sql += " ORDER BY v.supplier_name COLLATE NOCASE ASC,v.supplier_id ASC,"
                    + "v.purchase_date DESC,v.purchase_id DESC";
        } else {
            sql += " ORDER BY v.purchase_date DESC,v.purchase_id DESC";
        }
        LinkedHashMap<Long, Batch> result = new LinkedHashMap<Long, Batch>();
        Cursor c = db.rawQuery(sql, args);
        try {
            while (c.moveToNext()) {
                long id = c.getLong(0);
                Batch batch = result.get(id);
                if (batch == null) {
                    batch = new Batch(c);
                    result.put(id, batch);
                }
                if (soldTab) {
                    BigInteger amount = BigInteger.valueOf(c.getLong(11));
                    if ("USD".equals(c.getString(10))) batch.revenueUsd = batch.revenueUsd.add(amount);
                    else if ("RMB".equals(c.getString(10))) batch.revenueRmb = batch.revenueRmb.add(amount);
                }
            }
        } finally {
            c.close();
        }
        return new ArrayList<Batch>(result.values());
    }

    public Batch batch(long id) {
        Cursor c = db.rawQuery(STOCK + " FROM v_stock v WHERE v.purchase_id=?", new String[]{Long.toString(id)});
        try {
            return c.moveToFirst() ? new Batch(c) : null;
        } finally {
            c.close();
        }
    }

    public Rate currentRate() {
        Cursor c = db.rawQuery("SELECT exchange_rate_id,rate_scaled FROM exchange_rates"
                + " ORDER BY exchange_rate_id DESC LIMIT 1", null);
        try {
            return c.moveToFirst() ? new Rate(c.getLong(0),c.getLong(1)) : null;
        } finally {
            c.close();
        }
    }

    public long save(Batch selected, int quantity, long price, String currency,
            String date, Rate shownRate) {
        PurchaseValidation.total(quantity, price);
        PurchaseValidation.require("USD".equals(currency) || "RMB".equals(currency),
                PurchaseValidation.Reason.CURRENCY);
        db.beginTransaction();
        try {
            Batch current = batch(selected.id);
            if (current == null || !current.samePurchase(selected)) throw new Failure(Reason.CHANGED);
            if (current.stock < quantity) throw new Failure(Reason.STOCK);
            if (!DateUtils.today().equals(date) || date.compareTo(current.date) < 0)
                throw new Failure(Reason.DATE);
            Rate rate = currentRate();
            if (!currency.equals(current.currency) && rate == null)
                throw new Failure(Reason.RATE_REQUIRED);
            // Never silently substitute a different rate than the one displayed.
            if ((rate == null ? 0L : rate.id) != (shownRate == null ? 0L : shownRate.id))
                throw new Failure(Reason.CHANGED);
            ContentValues v = new ContentValues();
            v.put("purchase_id", current.id);
            v.put("sale_date", date);
            v.put("quantity", quantity);
            v.put("unit_price", price);
            v.put("currency", currency);
            if (rate == null) v.putNull("exchange_rate_id");
            else v.put("exchange_rate_id", rate.id);
            v.put("purchase_unit_cost", current.cost);
            v.put("purchase_currency", current.currency);
            long id = db.insertOrThrow("sales", null, v);
            db.setTransactionSuccessful();
            return id;
        } finally {
            db.endTransaction();
        }
    }
}
