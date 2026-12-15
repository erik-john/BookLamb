package com.library.manager.service;

import com.library.manager.util.DateUtils;
import com.library.manager.util.MoneyUtils;
import android.content.Context;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.library.manager.db.DatabaseHelper;
import java.io.IOException;

public final class SettingsStore {
    private final SQLiteDatabase db;
    public SettingsStore(Context c) throws IOException {
        db = DatabaseHelper.get(c).getWritableDatabase();
    }
    public String language() {
        Cursor c = db.rawQuery("SELECT setting_value FROM settings WHERE setting_key=?", new String[] {
            "language"
        });
        try {
            return c.moveToFirst() ? c.getString(0):"zh_CN";
        } finally {
            c.close();
        }
    }
    public void setLanguage(String value) {
        if (!"en".equals(value) && !"zh_CN".equals(value))throw new IllegalArgumentException();
        ContentValues v = new ContentValues();
        v.put("setting_key", "language");
        v.put("setting_value", value);
        if (db.insertWithOnConflict("settings", null, v, SQLiteDatabase.CONFLICT_REPLACE)<0)throw new IllegalStateException();
    }
    public Long currentRate() {
        Cursor c = db.rawQuery("SELECT rate_scaled FROM exchange_rates ORDER BY exchange_rate_id DESC LIMIT 1", null);
        try {
            return c.moveToFirst() ? Long.valueOf(c.getLong(0)):null;
        } finally {
            c.close();
        }
    }
    public static long parseRate(String value) {
        return MoneyUtils.parseRate(value);
    }
    public static String formatRate(long n) {
        return MoneyUtils.formatRate(n);
    }
    public void saveRate(long n) {
        if (n <= 0)throw new IllegalArgumentException();
        db.beginTransaction();
        try {
            Long old = currentRate();
            if (old == null || old.longValue() != n) {
                ContentValues v = new ContentValues();
                v.put("rate_date", DateUtils.today());
                v.put("rate_scaled", n);
                db.insertOrThrow("exchange_rates", null, v);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }
}
