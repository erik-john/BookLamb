package com.library.manager.service;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.library.manager.db.DatabaseHelper;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import static com.library.manager.service.PurchaseValidation.*;

public final class PurchaseStore {
    private final SQLiteDatabase db;

    public PurchaseStore(Context c) throws IOException {
        db = DatabaseHelper.get(c).getWritableDatabase();
    }

    public static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public Cursor suppliers() { return suppliers(0); }

    // Include the original supplier when editing a historical, inactive supplier's batch.
    public Cursor suppliers(long selected) {
        return db.rawQuery("SELECT supplier_id,name FROM suppliers WHERE is_active=1 OR supplier_id=? ORDER BY supplier_id",
                new String[]{Long.toString(selected)});
    }

    private static String containsPattern(String s) {
        return "%" + s.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    public Cursor titles(String s) {
        return db.rawQuery("SELECT title FROM books WHERE is_active=1 AND title LIKE ? ESCAPE '!' ORDER BY title LIMIT 30",
                new String[]{containsPattern(s)});
    }

    public Cursor list(String q, String from, String to) {
        dateRange(from, to);
        return db.rawQuery("SELECT purchase_id,title,supplier_name,supplier_id,quantity,unit_price,currency,purchase_date,book_id,net_sold FROM v_stock WHERE status='ACTIVE' AND purchase_date BETWEEN ? AND ? AND (title LIKE ? ESCAPE '!' OR supplier_name LIKE ? ESCAPE '!') ORDER BY purchase_date DESC,supplier_id,purchase_id DESC",
                new String[]{from, to, containsPattern(q), containsPattern(q)});
    }

    private Cursor row(long id) {
        return db.rawQuery("SELECT quantity,unit_price,currency,book_id,supplier_id,status,purchase_date FROM purchases WHERE purchase_id=?",
                new String[]{Long.toString(id)});
    }

    public boolean hasSales(long id) {
        Cursor c = db.rawQuery("SELECT 1 FROM sales WHERE purchase_id=? LIMIT 1",
                new String[]{Long.toString(id)});
        try { return c.moveToFirst(); } finally { c.close(); }
    }

    public long netSold(long id) {
        Cursor c = db.rawQuery("SELECT net_sold FROM v_stock WHERE purchase_id=?",
                new String[]{Long.toString(id)});
        try {
            require(c.moveToFirst(), Reason.NOT_EDITABLE);
            return c.getLong(0);
        } finally { c.close(); }
    }

    private void audit(long id, ContentValues v, String type, String date) {
        Cursor c = row(id);
        try {
            require(c.moveToFirst(), Reason.NOT_EDITABLE);
            ContentValues a = new ContentValues();
            a.put("purchase_id", id);
            a.put("adjustment_date", date);
            a.put("adjustment_type", type);
            String[] keys = {"quantity", "unit_price", "currency", "book_id", "supplier_id", "status"};
            for (int i = 0; i < keys.length; i++) {
                String k = keys[i];
                a.put("old_" + k, c.getString(i));
                a.put("new_" + k, v.containsKey(k) ? v.getAsString(k) : c.getString(i));
            }
            db.insertOrThrow("purchase_adjustments", null, a);
        } finally { c.close(); }
    }

    public void save(long id, long supplier, String title, int qty, long price, String currency) {
        require(supplier > 0, Reason.SUPPLIER);
        require(title != null && title.trim().length() > 0, Reason.TITLE);
        require("USD".equals(currency) || "RMB".equals(currency), Reason.CURRENCY);
        total(qty, price);
        title = title.trim();
        db.beginTransaction();
        try {
            String date = today();
            long oldBook = 0, oldSupplier = 0, oldPrice = 0, sold = 0;
            String oldCurrency = null;
            boolean locked = false;
            if (id != 0) {
                Cursor c = row(id);
                try {
                    require(c.moveToFirst() && date.equals(c.getString(6))
                            && "ACTIVE".equals(c.getString(5)), Reason.NOT_EDITABLE);
                    oldBook = c.getLong(3);
                    oldSupplier = c.getLong(4);
                    oldPrice = c.getLong(1);
                    oldCurrency = c.getString(2);
                } finally { c.close(); }
                locked = hasSales(id);
                sold = netSold(id);
                require(qty >= sold, Reason.BELOW_SOLD);
                if (locked) {
                    require(supplier == oldSupplier && price == oldPrice && currency.equals(oldCurrency), Reason.LOCKED);
                }
            }
            Cursor c = db.rawQuery("SELECT is_active FROM suppliers WHERE supplier_id=?", new String[]{Long.toString(supplier)});
            try {
                require(c.moveToFirst(), Reason.SUPPLIER);
                // An inactive supplier must not gain stock through an edit.
                require(c.getInt(0) == 1 || (locked && supplier == oldSupplier && qty == sold), Reason.SUPPLIER);
            } finally { c.close(); }

            long book;
            c = db.rawQuery("SELECT book_id FROM books WHERE title=?", new String[]{title});
            try {
                if (c.moveToFirst()) {
                    book = c.getLong(0);
                    if (locked) require(book == oldBook, Reason.LOCKED);
                } else {
                    require(!locked, Reason.LOCKED);
                    ContentValues b = new ContentValues();
                    b.put("title", title);
                    b.put("created_date", date);
                    book = db.insertOrThrow("books", null, b);
                }
            } finally { c.close(); }

            ContentValues v = new ContentValues();
            v.put("book_id", book);
            v.put("supplier_id", supplier);
            v.put("quantity", qty);
            v.put("unit_price", price);
            v.put("currency", currency);
            v.put("purchase_date", date);
            v.put("status", "ACTIVE");
            c = db.rawQuery("SELECT purchase_id,quantity,status FROM purchases WHERE book_id=? AND supplier_id=? AND purchase_date=? AND unit_price=? AND currency=? AND purchase_id<>?",
                    new String[]{Long.toString(book), Long.toString(supplier), date, Long.toString(price), currency, Long.toString(id)});
            try {
                if (c.moveToFirst()) {
                    require(id == 0, Reason.DUPLICATE);
                    long target = c.getLong(0);
                    boolean active = "ACTIVE".equals(c.getString(2));
                    int merged = mergedQuantity(active ? c.getLong(1) : 0, qty, price);
                    v.put("quantity", merged);
                    audit(target, v, active ? "MERGE" : "REACTIVATE", date);
                    require(db.update("purchases", v, "purchase_id=?", new String[]{Long.toString(target)}) == 1, Reason.NOT_EDITABLE);
                } else if (id == 0) {
                    db.insertOrThrow("purchases", null, v);
                } else {
                    audit(id, v, "CORRECTION", date);
                    require(db.update("purchases", v, "purchase_id=?", new String[]{Long.toString(id)}) == 1, Reason.NOT_EDITABLE);
                }
            } finally { c.close(); }
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }
}
