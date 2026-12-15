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

/** Inventory reads and atomic, batch-specific sale registration. */
public final class SaleStore {
    private final SQLiteDatabase db;
    private static final String STOCK = "SELECT purchase_id,book_id,supplier_id,title,"
            + "supplier_name,purchase_date,unit_price,currency,stock_quantity FROM v_stock";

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
        public final long id, bookId, supplierId, cost, stock;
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
        String term = query == null ? "" : query.trim();
        String sql = STOCK + " WHERE stock_quantity>0";
        String[] args = null;
        if (term.length() > 0) {
            String pattern = "%" + term.replace("!", "!!").replace("%", "!%")
                    .replace("_", "!_") + "%";
            sql += " AND (title LIKE ? ESCAPE '!' OR supplier_name LIKE ? ESCAPE '!')";
            args = new String[]{pattern, pattern};
        }
        // Use fixed SQL fragments, never user input in ORDER BY.
        if (sort == Sort.SUPPLIER) {
            sql += " ORDER BY supplier_name COLLATE NOCASE ASC,supplier_id ASC,"
                    + "purchase_date DESC,purchase_id DESC";
        } else {
            sql += " ORDER BY purchase_date DESC,purchase_id DESC";
        }
        ArrayList<Batch> result = new ArrayList<Batch>();
        Cursor c = db.rawQuery(sql, args);
        try {
            while (c.moveToNext()) result.add(new Batch(c));
        } finally {
            c.close();
        }
        return result;
    }

    public Batch batch(long id) {
        Cursor c = db.rawQuery(STOCK + " WHERE purchase_id=?", new String[]{Long.toString(id)});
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
