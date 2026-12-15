package com.library.manager.db;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.io.*;

public final class DatabaseHelper extends SQLiteOpenHelper {
    public static final String NAME = "library.db";
    public static final int SCHEMA_VERSION = 2;
    private static DatabaseHelper instance;
    private final Context app;

    public static synchronized DatabaseHelper get(Context context) throws IOException {
        if (instance == null) {
            Context app = context.getApplicationContext();
            install(app);
            instance = new DatabaseHelper(app);
        }
        return instance;
    }

    private DatabaseHelper(Context c) {
        super(c, NAME, null, SCHEMA_VERSION);
        app = c;
    }

    private static void install(Context c) throws IOException {
        File target = c.getDatabasePath(NAME);
        if (target.exists()) return; // Never overwrite an installed user database.
        File dir = target.getParentFile();
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("Database directory unavailable");
        File temp = new File(dir, NAME + ".tmp");
        try {
            InputStream in = c.getAssets().open("database/" + NAME);
            try {
                FileOutputStream out = new FileOutputStream(temp);
                try {
                    byte[] b = new byte[8192];
                    int n;
                    while ((n = in.read(b)) != -1) out.write(b, 0, n);
                    out.getFD().sync();
                } finally { out.close(); }
            } finally { in.close(); }
            SQLiteDatabase check = SQLiteDatabase.openDatabase(temp.getPath(), null, SQLiteDatabase.OPEN_READONLY);
            try {
                if (check.getVersion() != SCHEMA_VERSION || !check.isDatabaseIntegrityOk()) {
                    throw new IOException("Invalid database asset");
                }
            } finally { check.close(); }
            if (!temp.renameTo(target)) throw new IOException("Database install failed");
        } finally {
            if (temp.exists()) temp.delete();
        }
    }

    @Override public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        throw new IllegalStateException("Bundled database missing");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion == 1 && newVersion == 2) {
            // SQLiteOpenHelper wraps this callback and the version update in one transaction.
            // Do not change foreign_keys or user_version here, or swallow any failure.
            try {
                BufferedReader reader = new BufferedReader(new InputStreamReader(
                        app.getAssets().open("database/migrate_1_to_2.sql"), "UTF-8"));
                try {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        line = line.trim();
                        if (line.length() != 0 && !line.startsWith("--")) db.execSQL(line);
                    }
                } finally { reader.close(); }
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read database migration", e);
            }
            return;
        }
        throw new IllegalStateException("Unsupported database migration: " + oldVersion + " to " + newVersion);
    }
}
