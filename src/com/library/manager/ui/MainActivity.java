package com.library.manager.ui;

import com.library.manager.util.DateUtils;
import android.os.Bundle;
import android.content.Intent;
import android.view.View;
import android.widget.TextView;
import android.util.Log;
import com.library.manager.R;
import com.library.manager.db.DatabaseHelper;

public class MainActivity extends LocalizedActivity {
    @Override protected void onResume() {
        super.onResume();
        ((TextView)findViewById(R.id.current_date)).setText(DateUtils.today());
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        boolean ready = false;
        try {
            DatabaseHelper.get(this).getWritableDatabase();
            ready = true;
        } catch (Exception e) {
            Log.e("LibraryManager", "Database initialization failed", e);
        }
        ((TextView)findViewById(R.id.db_status)).setText(ready ? R.string.db_ready:R.string.db_error);
        ((TextView)findViewById(R.id.db_status)).setTextColor(android.graphics.Color.parseColor(ready ? "#368B69":"#B3261E"));
        bind(R.id.overview, OverviewActivity.class, ready);
        bind(R.id.suppliers, SuppliersActivity.class, ready);
        bind(R.id.buy_books, BuyBooksActivity.class, ready);
        bind(R.id.sales, SalesActivity.class, ready);
        bind(R.id.settings, SettingsActivity.class, ready);
    }
    private void bind(int id, final Class<?> screen, boolean ready) {
        View v = findViewById(id);
        v.setEnabled(ready);
        v.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                startActivity(new Intent(MainActivity.this, screen));
            }
        });
    }
}
