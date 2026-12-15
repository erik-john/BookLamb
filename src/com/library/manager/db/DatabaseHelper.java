package com.library.manager.db;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.io.*;
public final class DatabaseHelper extends SQLiteOpenHelper {
 public static final String NAME="library.db";
 private static DatabaseHelper instance;
 public static synchronized DatabaseHelper get(Context context) throws IOException {
  if(instance==null){ Context app=context.getApplicationContext(); install(app); instance=new DatabaseHelper(app); } return instance;
 }
 private DatabaseHelper(Context c){super(c,NAME,null,1);}
 private static void install(Context c) throws IOException {
  File target=c.getDatabasePath(NAME); if(target.exists()) return;
  File dir=target.getParentFile(); if(!dir.exists()&&!dir.mkdirs()) throw new IOException("Database directory unavailable");
  File temp=new File(dir,NAME+".tmp");
  try { InputStream in=c.getAssets().open("database/"+NAME);
   try { FileOutputStream out=new FileOutputStream(temp); try { byte[] b=new byte[8192]; int n; while((n=in.read(b))!=-1) out.write(b,0,n); out.getFD().sync(); } finally {out.close();} } finally {in.close();}
   SQLiteDatabase check=SQLiteDatabase.openDatabase(temp.getPath(),null,SQLiteDatabase.OPEN_READONLY);
   try {if(check.getVersion()!=1 || !check.isDatabaseIntegrityOk()) throw new IOException("Invalid database asset");} finally {check.close();}
   if(!temp.renameTo(target)) throw new IOException("Database install failed");
  } finally {if(temp.exists()) temp.delete();}
 }
 @Override public void onConfigure(SQLiteDatabase db){db.setForeignKeyConstraintsEnabled(true);}
 @Override public void onCreate(SQLiteDatabase db){throw new IllegalStateException("Bundled database missing");}
 @Override public void onUpgrade(SQLiteDatabase db,int oldVersion,int newVersion){throw new IllegalStateException("Migration not implemented");}
}
