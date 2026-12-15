package com.library.manager.service;

import com.library.manager.util.DateUtils;
import android.content.Context;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.library.manager.db.DatabaseHelper;
import java.io.IOException;

public final class SupplierStore {
    private final SQLiteDatabase db;
    public SupplierStore(Context c) throws IOException {
        db = DatabaseHelper.get(c).getWritableDatabase();
    }
    public Cursor list() {
        return db.rawQuery("SELECT supplier_id,name FROM suppliers WHERE is_active=1 ORDER BY supplier_id", null);
    }
    public void save(long id, String name) {
        name = name.trim();
        if (name.length() == 0)throw new IllegalArgumentException();
        ContentValues v = new ContentValues();
        v.put("name", name);
        if (id == 0) {
            v.put("created_date", DateUtils.today());
            db.insertOrThrow("suppliers", null, v);
        } else if (db.update("suppliers", v, "supplier_id=? AND is_active=1", new String[] {
            Long.toString(id)
        }) != 1)throw new IllegalStateException();
    }
    public boolean remove(long id) {
        db.beginTransaction();
        try {
            Cursor c = db.rawQuery("SELECT 1 FROM v_stock WHERE supplier_id=? AND stock_quantity>0 LIMIT 1", new String[] {
                Long.toString(id)
            });
            try {
                if (c.moveToFirst())return false;
            } finally {
                c.close();
            }
            ContentValues v = new ContentValues();
            v.put("is_active", 0);
            if (db.update("suppliers", v, "supplier_id=? AND is_active=1", new String[] {
                Long.toString(id)
            }) != 1)throw new IllegalStateException();
            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }
}
